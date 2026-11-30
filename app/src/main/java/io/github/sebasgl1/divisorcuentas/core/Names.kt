package io.github.sebasgl1.divisorcuentas.core

import java.text.Normalizer

/** Nombres de personas: "Ana", "ana" y "Ána " son la misma persona. */
object Names {
    fun key(name: String): String =
        Normalizer.normalize(name.trim(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("\\s+"), " ")

    fun same(a: String, b: String) = key(a) == key(b)

    /** ¿Ya hay alguien con ese nombre (sin importar mayúsculas ni tildes)? */
    fun taken(name: String, among: Collection<String>) = among.any { same(it, name) }

    /** Quita repetidos conservando el primero como se escribió. */
    fun distinct(names: List<String>): List<String> = names.distinctBy { key(it) }
}
