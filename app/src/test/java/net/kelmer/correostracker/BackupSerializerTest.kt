package net.kelmer.correostracker

import net.kelmer.correostracker.dataApi.model.local.LocalParcelReference
import net.kelmer.correostracker.list.backup.BackupParcel
import net.kelmer.correostracker.list.backup.BackupSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupSerializerTest {

    private fun parcel(trackingCode: String, name: String) =
        LocalParcelReference(
            code = name,
            trackingCode = trackingCode,
            parcelName = name,
            updateStatus = LocalParcelReference.UpdateStatus.OK
        )

    @Test
    fun exportAndImportKeepTrackingCodeAndName() {
        val json = BackupSerializer.toJson(listOf(parcel("PK1", "Zapatos \"rojos\""), parcel("PK2", "Libro")))

        assertEquals(
            listOf(BackupParcel("PK1", "Zapatos \"rojos\""), BackupParcel("PK2", "Libro")),
            BackupSerializer.fromJson(json)
        )
    }

    @Test
    fun existingAndBlankParcelsAreNotImported() {
        val added = BackupSerializer.newParcels(
            backup = listOf(BackupParcel("PK1", "Libro"), BackupParcel("PK1", "Otro"), BackupParcel(" ", "x"), BackupParcel("PK2")),
            existing = listOf(parcel("PK1", "Libro"))
        )

        assertEquals(listOf("PK1" to "Otro", "PK2" to "PK2"), added.map { it.trackingCode to it.parcelName })
        assertEquals(2, added.map { it.code }.toSet().size)
    }

    @Test
    fun invalidFilesAreRejected() {
        listOf("", "hello", "{}", """{"version":99,"parcels":[]}""").forEach {
            assertThrows(it, Exception::class.java) { BackupSerializer.fromJson(it) }
        }
    }
}
