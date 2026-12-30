package com.example.rentmanagement.integration

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
fun ContactPickerButton(onContactSelected: (name: String, phone: String) -> Unit) {
    val context = LocalContext.current
    var pendingContactPicker by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            val contact = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    null
                } else {
                    val id = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID))
                    val name = cursor.getString(
                        cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME),
                    ).orEmpty()
                    val phone = context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                        arrayOf(id),
                        "${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC",
                    )?.use { phones ->
                        if (phones.moveToFirst()) {
                            phones.getString(
                                phones.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            ).orEmpty()
                        } else {
                            ""
                        }
                    }.orEmpty()
                    name to phone
                }
            }
            if (contact != null) onContactSelected(contact.first, contact.second)
        }
    }
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingContactPicker) picker.launch(null)
        pendingContactPicker = false
    }

    TextButton(
        onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                picker.launch(null)
            } else {
                pendingContactPicker = true
                permission.launch(Manifest.permission.READ_CONTACTS)
            }
        },
    ) {
        Text("Choose from contacts")
    }
}
