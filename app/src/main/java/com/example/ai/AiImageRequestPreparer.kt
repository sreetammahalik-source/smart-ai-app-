package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.model.AttachedImage
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface AiImageRequestPreparer {
    suspend fun prepare(attachedImage: AttachedImage?): Result<PreparedImagePayload?>
}

class NoOpAiImageRequestPreparer : AiImageRequestPreparer {
    override suspend fun prepare(attachedImage: AttachedImage?): Result<PreparedImagePayload?> {
        return when (attachedImage) {
            null -> Result.success(null)
            is AttachedImage.SampleAsset -> Result.success(
                PreparedImagePayload.SampleAsset(
                    label = attachedImage.label,
                    sampleAssetKey = attachedImage.assetKey
                )
            )
            is AttachedImage.PickedUri -> Result.success(
                PreparedImagePayload.SampleAsset(
                    label = attachedImage.label,
                    sampleAssetKey = "img_sample_workspace"
                )
            )
        }
    }
}

class AndroidAiImageRequestPreparer(
    private val context: Context
) : AiImageRequestPreparer {

    override suspend fun prepare(attachedImage: AttachedImage?): Result<PreparedImagePayload?> =
        withContext(Dispatchers.IO) {
            when (attachedImage) {
                null -> Result.success(null)
                is AttachedImage.SampleAsset -> Result.success(
                    PreparedImagePayload.SampleAsset(
                        label = attachedImage.label,
                        sampleAssetKey = attachedImage.assetKey
                    )
                )
                is AttachedImage.PickedUri -> preparePickedUri(attachedImage)
            }
        }

    private fun preparePickedUri(picked: AttachedImage.PickedUri): Result<PreparedImagePayload?> {
        return runCatching {
            val uri = Uri.parse(picked.uriString)
            val resolver = context.contentResolver
            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read selected image from device.")

            if (rawBytes.isEmpty()) {
                error("Selected image file is empty.")
            }

            // Downscale and compress safely to keep payload under backend size limits without activating paid image AI
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Selected file is not a supported image.")

            val maxDimension = 1024
            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
            )
            val scaledBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (scaledBitmap !== decoded) {
                scaledBitmap.recycle()
            }
            decoded.recycle()

            val jpegBytes = out.toByteArray()
            val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

            PreparedImagePayload.EncodedBytes(
                label = picked.label,
                mimeType = "image/jpeg",
                byteSize = jpegBytes.size,
                base64Data = encoded
            )
        }
    }
}
