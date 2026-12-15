package com.mytelecloud.app

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.io.RandomAccessFile

/**
 * Media3 DataSource that asks TDLib for bounded byte ranges instead of downloading
 * the complete Telegram video. Only the currently requested range is buffered.
 */
class TelegramVideoDataSource(
    private val fileId: Int,
    private val fileSize: Long
) : DataSource {
    companion object {
        const val SCHEME = "teleskyvideo"
        private const val RANGE_BYTES = 1024 * 1024
    }

    private var currentUri: Uri? = null
    private var position = 0L
    private var bytesRemaining = C.LENGTH_UNSET.toLong()
    private var currentRangeStart = -1L
    private var currentRangeEnd = -1L
    private var currentPath = ""
    private var currentDownloadOffset = 0L
    private var currentRangeComplete = false
    private var closed = false

    override fun addTransferListener(transferListener: TransferListener) = Unit

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri
        position = dataSpec.position
        bytesRemaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            fileSize > 0L -> (fileSize - position).coerceAtLeast(0L)
            else -> C.LENGTH_UNSET.toLong()
        }
        closed = false
        TelegramAuthManager.reportVideoStreamProgress(fileId, 0)
        return bytesRemaining
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (closed) throw IOException("Video stream is closed.")
        if (bytesRemaining == 0L || (fileSize > 0L && position >= fileSize)) return C.RESULT_END_OF_INPUT

        if (position < currentRangeStart || position >= currentRangeEnd) {
            loadRangeAtCurrentPosition()
        }

        val availableInRange = (currentRangeEnd - position).coerceAtLeast(0L)
        if (availableInRange <= 0L) return C.RESULT_END_OF_INPUT
        val requested = minOf(length.toLong(), availableInRange, bytesRemaining.takeIf { it >= 0L } ?: Long.MAX_VALUE).toInt()
        if (requested <= 0) return C.RESULT_END_OF_INPUT

        val file = RandomAccessFile(currentPath, "r")
        val absoluteEnd = position + requested
        val seekPosition = if (currentRangeComplete) {
            position
        } else {
            val relative = position - currentDownloadOffset
            val absoluteFits = file.length() >= absoluteEnd
            if (absoluteFits) position else relative
        }
        if (seekPosition < 0L) {
            file.close()
            throw IOException("Invalid Telegram video range offset.")
        }
        file.seek(seekPosition)
        val count = try {
            file.read(buffer, offset, requested)
        } finally {
            file.close()
        }
        if (count <= 0) throw IOException("Telegram video data is not available yet.")

        position += count
        if (bytesRemaining >= 0L) bytesRemaining -= count
        val target = minOf(RANGE_BYTES.toLong(), (fileSize - currentRangeStart).takeIf { it > 0L } ?: RANGE_BYTES.toLong())
        val loaded = (position - currentRangeStart).coerceAtLeast(0L)
        val percent = if (target > 0L) ((loaded * 95L) / target).toInt().coerceIn(1, 95) else 5
        TelegramAuthManager.reportVideoStreamProgress(fileId, percent)
        return count
    }

    private fun loadRangeAtCurrentPosition() {
        val remaining = if (fileSize > 0L) (fileSize - position).coerceAtLeast(0L) else RANGE_BYTES.toLong()
        if (remaining == 0L) {
            currentRangeStart = position
            currentRangeEnd = position
            return
        }
        val requestBytes = minOf(RANGE_BYTES.toLong(), remaining).toInt()
        val chunk = try {
            TelegramAuthManager.awaitVideoStreamChunk(fileId, position, requestBytes)
        } catch (error: Exception) {
            throw IOException(error.message ?: "Unable to load video from Telegram.", error)
        }
        currentRangeStart = position
        currentRangeEnd = position + chunk.availableBytes.coerceAtLeast(0L)
        currentPath = chunk.path
        currentDownloadOffset = chunk.downloadOffset
        currentRangeComplete = chunk.complete
        if (currentPath.isBlank() || currentRangeEnd <= currentRangeStart) {
            throw IOException("Telegram returned an empty video buffer.")
        }
        val target = minOf(RANGE_BYTES.toLong(), (fileSize - currentRangeStart).takeIf { it > 0L } ?: RANGE_BYTES.toLong())
        TelegramAuthManager.reportVideoStreamProgress(
            fileId,
            ((chunk.availableBytes.coerceAtMost(target) * 95L) / target.coerceAtLeast(1L)).toInt().coerceIn(1, 95)
        )
    }

    override fun getUri(): Uri? = currentUri

    override fun getResponseHeaders(): Map<String, List<String>> = emptyMap()

    override fun close() {
        closed = true
        currentUri = null
        currentPath = ""
        currentRangeStart = -1L
        currentRangeEnd = -1L
    }

    class Factory(private val context: Context) : DataSource.Factory {
        private val fallbackFactory = DefaultDataSource.Factory(context)

        override fun createDataSource(): DataSource {
            val fallback = fallbackFactory.createDataSource()
            return object : DataSource {
                private var delegate: DataSource? = null

                override fun addTransferListener(transferListener: TransferListener) {
                    fallback.addTransferListener(transferListener)
                }

                override fun open(dataSpec: DataSpec): Long {
                    val selected = if (dataSpec.uri.scheme == SCHEME) {
                        val id = dataSpec.uri.lastPathSegment?.toIntOrNull()
                            ?: throw IOException("Invalid TeleSky video identifier.")
                        val size = dataSpec.uri.getQueryParameter("size")?.toLongOrNull() ?: 0L
                        TelegramVideoDataSource(id, size)
                    } else fallback
                    delegate = selected
                    return selected.open(dataSpec)
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                    delegate?.read(buffer, offset, length) ?: throw IOException("Data source is not open.")

                override fun getUri(): Uri? = delegate?.uri

                override fun getResponseHeaders(): Map<String, List<String>> =
                    delegate?.responseHeaders ?: emptyMap()

                override fun close() {
                    try {
                        delegate?.close()
                    } finally {
                        delegate = null
                    }
                }
            }
        }
    }
}
