package net.kelmer.correostracker.list.backup

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import net.kelmer.correostracker.dataApi.model.local.LocalParcelReference
import java.util.UUID

@JsonClass(generateAdapter = true)
data class Backup(
    val version: Int,
    val parcels: List<BackupParcel>
)

/** Only what the user typed; statuses are fetched again on the importing device. */
@JsonClass(generateAdapter = true)
data class BackupParcel(
    val trackingCode: String,
    val name: String = ""
)

object BackupSerializer {

    const val VERSION = 1

    private val adapter = Moshi.Builder().build().adapter(Backup::class.java).indent("  ")

    fun toJson(parcels: List<LocalParcelReference>): String =
        adapter.toJson(Backup(VERSION, parcels.map { BackupParcel(it.trackingCode, it.parcelName) }))

    /** @throws Exception if [json] is not a backup this version understands. */
    fun fromJson(json: String): List<BackupParcel> {
        val backup = requireNotNull(adapter.fromJson(json))
        require(backup.version == VERSION) { "Unsupported backup version ${backup.version}" }
        return backup.parcels
    }

    /** Parcels from [backup] that are not in [existing] yet, so importing twice adds nothing. */
    fun newParcels(
        backup: List<BackupParcel>,
        existing: List<LocalParcelReference>
    ): List<LocalParcelReference> {
        val known = existing.map { it.trackingCode to it.parcelName }.toSet()
        return backup
            .map {
                val trackingCode = it.trackingCode.trim()
                trackingCode to it.name.trim().ifBlank { trackingCode }
            }
            .filter { (trackingCode, name) -> trackingCode.isNotEmpty() && (trackingCode to name) !in known }
            .map { (trackingCode, name) ->
                LocalParcelReference(
                    code = UUID.randomUUID().toString(),
                    trackingCode = trackingCode,
                    parcelName = name,
                    updateStatus = LocalParcelReference.UpdateStatus.UNKNOWN
                )
            }
    }
}
