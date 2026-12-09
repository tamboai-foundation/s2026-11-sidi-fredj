package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms




class Media : TModel<Media>() {
    var file      = FileField()                       // la référence du fichier, pas ses octets
    var type      = TextField().default("")           // "image" ou "video"
    var sizeBytes = IntField().default(0)

    @TMignore var file_      by file
    @TMignore var type_      by type
    @TMignore var sizeBytes_ by sizeBytes

    companion object {
        val tms by lazy { Tms(Media::class) }
    }
}