/*
 * Copyright (C) 2025 Shubham Panchal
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

package io.shubham0204.smollmandroid.server

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.data.AppDB
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject

class OpenAIServerTileService : TileService() {

    private val serverManager: OpenAIServerManager by inject()
    private val appDB: AppDB by inject()
    private var tileScope: CoroutineScope? = null

    @Volatile private var hasModels: Boolean = true

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        tileScope = scope

        scope.launch {
            hasModels = withContext(Dispatchers.IO) { appDB.getModelsList().isNotEmpty() }
            updateTile(serverManager.state.value)
            serverManager.state.collect { state ->
                updateTile(state)
            }
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun { toggleServer() }
    }

    private fun toggleServer() {
        val state = serverManager.state.value
        if (state.isLoadingModel) return

        if (state.isRunning) {
            OpenAIServerService.stop(this)
            return
        }

        val scope = tileScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch(Dispatchers.IO) {
            val models = appDB.getModelsList()
            if (models.isEmpty()) {
                hasModels = false
                withContext(Dispatchers.Main.immediate) {
                    updateTile(serverManager.state.value)
                }
                return@launch
            }
            hasModels = true
            val currentConfig = serverManager.state.value.config
            val effectiveConfig =
                if (currentConfig.modelId == -1L) {
                    val firstModel = models.first()
                    currentConfig.copy(
                        modelId = firstModel.id,
                        contextSize = firstModel.contextSize.toLong().coerceAtMost(4096L),
                    )
                } else {
                    currentConfig
                }
            serverManager.updateConfig(effectiveConfig)
            OpenAIServerService.start(this@OpenAIServerTileService, effectiveConfig)
        }
    }

    private fun updateTile(state: OpenAIServerState) {
        val tile = qsTile ?: return
        tile.label = getString(R.string.server_tile_label)

        when {
            state.isLoadingModel -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.server_tile_loading)
                }
            }

            state.isRunning -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = state.loadedModelName ?: getString(R.string.server_tile_running)
                }
            }

            !hasModels -> {
                tile.state = Tile.STATE_UNAVAILABLE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.server_tile_no_models)
                }
            }

            else -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.server_tile_stopped)
                }
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            requestListeningState(
                context,
                ComponentName(context, OpenAIServerTileService::class.java),
            )
        }
    }
}
