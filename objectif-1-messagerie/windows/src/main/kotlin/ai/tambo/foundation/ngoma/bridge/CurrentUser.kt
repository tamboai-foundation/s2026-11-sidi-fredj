package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.User

/** L'utilisateur connecté, partagé par les écrans et les trois bridges. */
object CurrentUser {
    /** Vaut 1 au départ : c'est l'utilisateur des mocks. */
    var id: Int = 1
        private set

    /** À appeler après une connexion, une inscription ou une session restaurée. */
    fun open(user: User) {
        id = user.uiId
    }

    /** À appeler à la déconnexion. 0 = personne. */
    fun close() {
        id = 0
    }
}

/** L'interface utilise des Int, TModeler des Long : la conversion se fait ici seulement. */
val User.uiId: Int get() = _id_.toInt()