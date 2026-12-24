package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** Not a field of [Backup], as these are read and written one at a time to never hold them all. */
@Serializable
class BackupMomentImage(
    @ProtoNumber(1) val fileName: String,
    @ProtoNumber(2) val bytes: ByteArray,
)
