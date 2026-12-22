package net.kelmer.correostracker.list.backup

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.reactivex.Completable
import io.reactivex.Single
import net.kelmer.correostracker.dataApi.repository.local.LocalParcelRepository
import java.io.IOException
import javax.inject.Inject

/** Reads and writes backup files picked through the system file picker. */
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localParcelRepository: LocalParcelRepository
) {

    /** @return the number of parcels written. */
    fun export(uri: Uri): Single<Int> =
        localParcelRepository.getParcels().firstOrError()
            .map { parcels ->
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Cannot write $uri")
                stream.bufferedWriter().use { it.write(BackupSerializer.toJson(parcels)) }
                parcels.size
            }

    /** Adds the missing parcels, never touching existing ones. @return the number added. */
    fun import(uri: Uri): Single<Int> =
        Single.fromCallable {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Cannot read $uri")
            BackupSerializer.fromJson(stream.bufferedReader().use { it.readText() })
        }.flatMap { backup ->
            localParcelRepository.getParcels().firstOrError()
                .flatMap { existing ->
                    val parcels = BackupSerializer.newParcels(backup, existing)
                    Completable.concat(parcels.map { localParcelRepository.saveParcel(it) })
                        .toSingleDefault(parcels.size)
                }
        }
}
