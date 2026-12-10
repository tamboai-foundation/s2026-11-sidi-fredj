package ai.tambo.foundation.ngoma.models

import ai.tambo.tmodeler.field.advanced.BoolField
import ai.tambo.tmodeler.field.advanced.ModelField
import ai.tambo.tmodeler.field.common.IntField
import ai.tambo.tmodeler.field.common.TextField
import ai.tambo.tmodeler.field.media.FileField
import ai.tambo.tmodeler.model.TMignore
import ai.tambo.tmodeler.model.TModel
import ai.tambo.tmodeler.ms.Tms


class User : TModel<User>() {                         

    var name         = TextField().default("")        
    var identifier   = TextField().default("").unique()
    var passwordHash = TextField().default("")
    var bio          = TextField().default("")
    var joinedAt     = IntField().default(0)
    var deleted      = BoolField().default(false)

    @TMignore var name_         by name               
    @TMignore var identifier_   by identifier
    @TMignore var passwordHash_ by passwordHash
    @TMignore var bio_          by bio
    @TMignore var joinedAt_     by joinedAt
    @TMignore var deleted_      by deleted

    companion object {
        val tms by lazy { Tms(User::class) }    
    }
}