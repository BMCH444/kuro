package tachiyomi.domain.category.model

import java.io.Serializable

data class Category(
    val id: Long,
    val name: String,
    val order: Long,
    val flags: Long,
) : Serializable {

    val isSystemCategory: Boolean = id == UNCATEGORIZED_ID

    /** Stands for the whole library, and is not stored. */
    val isWholeLibrary: Boolean = id == WHOLE_LIBRARY_ID

    companion object {
        const val UNCATEGORIZED_ID = 0L
        const val WHOLE_LIBRARY_ID = -1L
    }
}
