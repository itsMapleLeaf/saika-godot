package app.archipelago

import kotlinx.serialization.Serializable


@Serializable
data class Version(
    val major: Int,
    val minor: Int,
    val build: Int,
) {
    // declared here so the AP server can correctly parse this as a `Version` object
    val `class` = "Version"
}
