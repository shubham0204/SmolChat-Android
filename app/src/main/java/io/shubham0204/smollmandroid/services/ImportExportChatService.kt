/*
 * Copyright (C) 2026 Shubham Panchal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.shubham0204.smollmandroid.services

import android.content.Context
import android.net.Uri
import android.widget.Toast
import io.shubham0204.smollmandroid.data.AppDB
import io.shubham0204.smollmandroid.data.Chat
import io.shubham0204.smollmandroid.data.dto.ImportExportChatDTO
import io.shubham0204.smollmandroid.data.dto.toChat
import io.shubham0204.smollmandroid.data.dto.toChatMessage
import io.shubham0204.smollmandroid.data.dto.toImportExportChatDTO
import io.shubham0204.smollmandroid.data.dto.toImportExportChatMessageDTO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.OutputStream

@Single
class ImportExportChatService(
    private val context: Context,
    private val appDB: AppDB,
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    companion object {
        fun getJsonFileName(chatName: String): String {
            return chatName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        }
    }

    suspend fun export(chat: Chat, jsonFileUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            val messages =
                appDB.getMessagesForModel(chat.id).map { it.toImportExportChatMessageDTO() }
            val chatToBeExported = chat.toImportExportChatDTO()
            chatToBeExported.messages = messages
            val chatJson = json.encodeToString(chatToBeExported)
            var jsonFileOutputStream: OutputStream? = null
            try {
                jsonFileOutputStream = context.contentResolver.openOutputStream(jsonFileUri)
            } catch (_: FileNotFoundException) {
                Toast.makeText(context, "File to export chat was not found.", Toast.LENGTH_LONG)
                    .show()
                return@withContext false
            }
            if (jsonFileOutputStream == null) {
                showToastMessage("File to export chat was not found.")
                return@withContext false
            }
            jsonFileOutputStream.use { outputStream ->
                outputStream.write(chatJson.toByteArray(Charsets.UTF_8))
            }
            showToastMessage("Chat exported as file")
            return@withContext true
        }

    suspend fun import(jsonFileUri: Uri): Pair<Boolean, Chat?> =
        withContext(Dispatchers.IO) {
            var jsonFileInputStream: InputStream?
            try {
                jsonFileInputStream = context.contentResolver.openInputStream(jsonFileUri)
            } catch (_: FileNotFoundException) {
                showToastMessage("File to import chat was not found.")
                return@withContext false to null
            }
            if (jsonFileInputStream == null) {
                showToastMessage("Failed to open file for importing chat.")
                return@withContext false to null
            }

            val chatJson = jsonFileInputStream.readBytes().toString(Charsets.UTF_8)
            jsonFileInputStream.close()

            val importedChatDTO: ImportExportChatDTO
            try {
                importedChatDTO = json.decodeFromString<ImportExportChatDTO>(chatJson)
            } catch (e: SerializationException) {
                showToastMessage("Failed to parse chat JSON: ${e.message}")
                return@withContext false to null
            } catch (e: IllegalArgumentException) {
                showToastMessage("Invalid argument: ${e.message}")
                return@withContext false to null
            }

            val importedChat = appDB.addChat(importedChatDTO.toChat())
            importedChatDTO.messages
                .map { it.toChatMessage(importedChat.id) }
                .let { messages ->
                    appDB.addMessages(messages)
                }

            showToastMessage("Chat imported from file")
            return@withContext true to importedChat
        }

    private suspend fun showToastMessage(message: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
}
