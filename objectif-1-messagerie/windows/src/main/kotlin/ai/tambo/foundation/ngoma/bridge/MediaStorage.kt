package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Media
import ai.tambo.tmodeler.field.media.utils.TFile
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TmsScope
import java.io.File
import java.util.UUID

/** Enregistre les photos et vidéos choisies dans l'interface. */
object MediaStorage {
    private const val DIR = "data/media"
    private val IMAGES = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")

    /** Copie le fichier dans l'application et crée sa ligne Media. Renvoie null si le fichier n'existe pas. */
    context(TmsScope)
    fun save(sourcePath: String): Media? {
        val source = File(sourcePath)
        if (!source.isFile) return null

        val extension = source.extension.lowercase()
        File(DIR).mkdirs()
        val copy = File(DIR, "${UUID.randomUUID()}.$extension")
        source.copyTo(copy)

        val media = Media()
        media.file_ = TFile(copy.path)
        media.type_ = if (extension in IMAGES) "image" else "video"
        media.sizeBytes_ = copy.length()
        media.save()
        return media
    }

    /** Le chemin du fichier, tel que l'interface l'attend dans Post.mediaPath. */
    fun pathOf(media: Media): String = media.file_.path()
}