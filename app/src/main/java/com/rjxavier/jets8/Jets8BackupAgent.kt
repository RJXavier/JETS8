package com.rjxavier.jets8

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.Build
import android.os.ParcelFileDescriptor
import com.rjxavier.jets8.data.PREFS_FILE
import com.rjxavier.jets8.data.Prefs

/**
 * Full backup as the backup rules describe, except that cloud backups are skipped when the user
 * turned Google cloud backup off. Phone-to-phone transfer still copies everything.
 */
class Jets8BackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        // Android 8 can't tell a transfer from a cloud backup, so there "off" skips both.
        val transfer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            data.transportFlags and FLAG_DEVICE_TO_DEVICE_TRANSFER != 0
        val cloudOn = getSharedPreferences(PREFS_FILE, MODE_PRIVATE).getBoolean(Prefs.K_CLOUD_BACKUP, true)
        if (transfer || cloudOn) super.onFullBackup(data)
    }

    // Key/value backup isn't used: fullBackupOnly in the manifest sends everything through onFullBackup.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) {}
    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) {}
}
