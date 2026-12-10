package ua.com.merchik.merchik.dialogs

import android.content.Context
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.database.realm.RealmManager

object SamplePhotoPreview {
    private const val HIDE_INFORMATION_ON_OPEN = "hide_information_on_open"

    fun showSample(
        context: Context,
        sample: SamplePhotoSDB,
        galleryAction: Boolean = false,
        onCamera: (() -> Unit) -> Unit
    ) {
        val photoId = sample.photoId?.takeIf { it > 0 }?.toString()
        val photo = photoId?.let { RealmManager.getPhotoById(null, it) }
        val comment = listOfNotNull(sample.nm, sample.about)
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        show(context, photo, comment, sample.id, photoId, galleryAction, onCamera)
    }

    fun show(
        context: Context,
        photo: StackPhotoDB?,
        comment: String?,
        sampleId: Int?,
        photoId: String? = photo?.photoServerId,
        galleryAction: Boolean = false,
        onCamera: (() -> Unit) -> Unit
    ) {
        val preferences = context.getSharedPreferences("sample_photo_settings", Context.MODE_PRIVATE)
        val dialog = DialogFullPhotoR(context)
        dialog.setTitle(sampleId?.let { "Зразок ($it)" } ?: "Зразок")
        dialog.setCommentTitle("Інформація")
        dialog.setComment(comment?.takeIf { it.isNotBlank() } ?: "Інформація відсутня")
        dialog.commentOn = !preferences.getBoolean(HIDE_INFORMATION_ON_OPEN, false)
        dialog.setCommentDialogSetup { informationDialog ->
            informationDialog.setBottomCheckbox(
                "Більше не показувати",
                preferences.getBoolean(HIDE_INFORMATION_ON_OPEN, false)
            ) { _, checked ->
                preferences.edit().putBoolean(HIDE_INFORMATION_ON_OPEN, checked).apply()
                dialog.commentOn = !checked
            }
        }
        if (galleryAction) {
            dialog.setGallery { onCamera { dialog.dismiss() } }
        } else {
            dialog.setCamera { onCamera { dialog.dismiss() } }
            dialog.setCameraPulseEnabled(true)
        }
        dialog.setClose { dialog.dismiss() }
        dialog.show()

        dialog.setCatalogPhotoWithDownload(photo, photoId, CatalogPhotoSource.SAMPLE)
    }
}
