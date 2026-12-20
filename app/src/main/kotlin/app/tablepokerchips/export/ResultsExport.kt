package app.tablepokerchips.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import app.tablepokerchips.data.SavedGame
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.engine.Phase
import app.tablepokerchips.engine.Player
import app.tablepokerchips.engine.formatChips
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/** Turns a game's standings into text or a picture, and hands either to another app through the share sheet. */
object ResultsExport {
    private const val APP_NAME = "Table Poker Chips"

    /** The folder of the cache that the share sheet may read, as named in res/xml/file_paths.xml. */
    private const val SHARED_DIR = "shared"
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

    /** Players from the biggest winner to the biggest loser, counting what each paid for chips. */
    fun standings(state: GameState): List<Player> =
        state.players.sortedWith(compareByDescending<Player> { it.net }.thenByDescending { it.stack })

    fun net(player: Player): String {
        val net = player.net
        return if (net > 0) "+${formatChips(net)}" else formatChips(net)
    }

    /** "1 extra buy-in", "2 extra buy-ins", or null for none. */
    fun extraBuyIns(player: Player): String? =
        when (player.rebuys) {
            0 -> null
            1 -> "1 extra buy-in"
            else -> "${player.rebuys} extra buy-ins"
        }

    private fun paid(player: Player): String = "paid ${formatChips(player.boughtIn)}"

    fun summary(game: SavedGame): String {
        val state = game.state
        val date = dateFormat.format(Instant.ofEpochMilli(game.createdAt).atZone(ZoneId.systemDefault()))
        val hands = if (state.handNumber == 1) "1 hand" else "${state.handNumber} hands"
        return "$date • $hands • blinds ${formatChips(state.smallBlind)}/${formatChips(state.bigBlind)}"
    }

    /** Chips in the middle of an unfinished hand, which no stack counts yet. */
    fun potNote(state: GameState): String? =
        if (state.phase != Phase.BETWEEN_HANDS && state.potTotal > 0) {
            "Hand in progress: ${formatChips(state.potTotal)} in the pot not counted."
        } else {
            null
        }

    fun text(game: SavedGame): String =
        buildString {
            appendLine("$APP_NAME • results")
            appendLine(summary(game))
            appendLine()
            standings(game.state).forEachIndexed { index, player ->
                val buyIns = extraBuyIns(player)?.let { ", $it" }.orEmpty()
                appendLine("${index + 1}. ${player.name}: ${formatChips(player.stack)} (${net(player)}$buyIns)")
            }
            potNote(game.state)?.let {
                appendLine()
                appendLine(it)
            }
        }.trimEnd()

    fun shareText(
        context: Context,
        game: SavedGame,
    ) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text(game))
            }
        launch(context, send)
    }

    /**
     * Draws the picture of [game] and writes it where the share sheet can read it, under a name of its own,
     * so that sharing again never changes a picture another app is still reading. Too slow for the main thread.
     */
    fun writeImage(
        context: Context,
        game: SavedGame,
    ): Uri {
        val dir = File(context.cacheDir, SHARED_DIR)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create $dir")
        val file = File(dir, "${game.id}-${System.currentTimeMillis()}.png")
        val bitmap = image(game)
        try {
            file.outputStream().use {
                if (!bitmap.compress(
                        Bitmap.CompressFormat.PNG,
                        100,
                        it,
                    )
                ) {
                    throw IOException("Cannot encode the picture")
                }
            }
        } catch (failure: IOException) {
            file.delete()
            throw failure
        } finally {
            bitmap.recycle()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Removes the pictures made for sharing: those of the game [gameId], or all of them. */
    fun deleteImages(
        cacheDir: File,
        gameId: String? = null,
    ) {
        File(cacheDir, SHARED_DIR)
            .listFiles { file -> gameId == null || file.name.startsWith("$gameId-") }
            ?.forEach { it.delete() }
    }

    /** Shares the picture written by [writeImage], with the same results as text alongside for apps that take a caption. */
    fun shareImage(
        context: Context,
        game: SavedGame,
        uri: Uri,
    ) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, text(game))
                // Lets the receiving app, and the preview in the share sheet, read this one file.
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        launch(context, send)
    }

    private fun launch(
        context: Context,
        send: Intent,
    ) {
        // A device with nothing to share to has nothing to open; that is not worth a crash.
        runCatching { context.startActivity(Intent.createChooser(send, "Share results")) }
    }

    /** The standings as a picture: a scoreboard on green felt, one row per player. */
    fun image(game: SavedGame): Bitmap {
        val players = standings(game.state)
        val note = potNote(game.state)
        val width = 1080
        val margin = 64f
        val rowHeight = 112f
        val rowGap = 14f
        val headerHeight = 300f
        val footerHeight = if (note != null) 150f else 96f
        val height = (headerHeight + players.size * (rowHeight + rowGap) + footerHeight).toInt()

        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF0A5236.toInt())

        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        fun paint(
            size: Float,
            color: Long,
            typeface: Typeface = Typeface.DEFAULT,
            align: Paint.Align = Paint.Align.LEFT,
        ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color.toInt()
            this.typeface = typeface
            textAlign = align
        }

        canvas.drawText(APP_NAME, margin, 118f, paint(68f, 0xFFFFD45A, bold))
        canvas.drawText("Results", margin, 186f, paint(46f, 0xFFF4FFF8, bold))
        canvas.drawText(summary(game), margin, 244f, paint(34f, 0xFFC9EBDA))

        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E6341.toInt() }
        val leaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF177853.toInt() }
        val rankPaint = paint(40f, 0xFFFFD45A, bold)
        val namePaint = paint(44f, 0xFFFFFFFF, bold)
        val stackPaint = paint(44f, 0xFFFFFFFF, bold, Paint.Align.RIGHT)
        val detailPaint = paint(30f, 0xFFC9EBDA, align = Paint.Align.RIGHT)
        val netPaint = paint(40f, 0xFFC9EBDA, bold, Paint.Align.RIGHT)

        // Columns from the right: the result, then the stack over what was paid in, then the name in what is left.
        // Each is as wide as its widest entry, and never narrower than ordinary amounts need.
        val right = width - margin
        val columnGap = 36f
        val netWidth = max(214f, players.maxOf { netPaint.measureText(net(it)) })
        val stackRight = right - netWidth - columnGap
        val stackWidth =
            max(204f, players.maxOf { max(stackPaint.measureText(formatChips(it.stack)), detailPaint.measureText(paid(it))) })
        val nameLeft = margin + 78f
        val nameWidth = (stackRight - stackWidth - columnGap - nameLeft).coerceAtLeast(0f)

        players.forEachIndexed { index, player ->
            val top = headerHeight + index * (rowHeight + rowGap)
            val row = RectF(margin / 2, top, width - margin / 2, top + rowHeight)
            canvas.drawRoundRect(row, 28f, 28f, if (index == 0) leaderPaint else rowPaint)

            val baseline = top + rowHeight / 2 + 16f
            canvas.drawText("${index + 1}.", margin, baseline, rankPaint)

            val net = player.net
            netPaint.color =
                when {
                    net > 0 -> 0xFF9CF2BF
                    net < 0 -> 0xFFFFB0A6
                    else -> 0xFFC9EBDA
                }.toInt()
            canvas.drawText(net(player), right, baseline, netPaint)
            canvas.drawText(formatChips(player.stack), stackRight, top + 54f, stackPaint)
            canvas.drawText(paid(player), stackRight, top + 94f, detailPaint)

            val name = TextUtils.ellipsize(player.name, namePaint, nameWidth, TextUtils.TruncateAt.END).toString()
            canvas.drawText(name, nameLeft, baseline, namePaint)
        }

        val footerTop = headerHeight + players.size * (rowHeight + rowGap)
        if (note != null) canvas.drawText(note, margin, footerTop + 52f, paint(32f, 0xFFFFE9A6))
        canvas.drawText(
            "Chips left • paid in • result",
            width - margin,
            height - 40f,
            paint(28f, 0xFF8CC7AC, align = Paint.Align.RIGHT),
        )
        return bitmap
    }
}
