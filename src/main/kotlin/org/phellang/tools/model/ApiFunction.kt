package org.phellang.tools.model

import com.google.gson.annotations.SerializedName

/** What the registry needs of an entry in `api.json`. */
data class ApiFunction(
    val namespace: String,
    val name: String,
    val description: String,
    val signatures: List<String>,
    val githubUrl: String = "",
    val meta: ApiFunctionMeta? = null,
)

data class ApiFunctionMeta(
    val example: String? = null,
    val deprecated: String? = null,
    @SerializedName("superseded-by") val supersededBy: String? = null,
    val macro: Boolean? = null,
)
