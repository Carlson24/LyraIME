/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.soundeffect

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.LuaThemeBridge
import com.carlson.lyraime.ime.keyboard.InputFeedbackManager
import timber.log.Timber
import java.io.File

object SoundEffectManager {

    private val userDir: File
        get() = DataManager.themesDir.resolve("soundeffect").also { it.mkdirs() }

    private fun listSounds(): MutableList<SoundEffect> {
        fun list(dir: File) = dir.listFiles { f -> f.name.endsWith(".sound.lua") }.orEmpty().toList()
        val files = list(userDir)
        return files
            .mapNotNull decode@{ f ->
                val effect = try {
                    val json = LuaThemeBridge.nativeLoadSoundEffect(f.absolutePath)
                    val result = com.carlson.lyraime.data.theme.Theme.json.decodeFromString<SoundEffect>(json)
                    if (result.name.isEmpty()) {
                        result.copy(name = f.nameWithoutExtension.removeSuffix(".sound"))
                    } else {
                        result
                    }
                } catch (e: Exception) {
                    Timber.w(e, "Failed to decode sound effect descriptor '${f.absolutePath}'")
                    null
                }
                return@decode effect
            }.toMutableList()
    }

    private fun getEffect(name: String) = userEffects.find { it.name == name }

    private val userEffects: MutableList<SoundEffect> get() = listSounds()

    private var soundEffectPref by AppPrefs.defaultInstance().keyFeedback.customSoundEffect

    private var layoutSoundTheme = ""

    /** Whether a valid sound theme is currently bound to the active keyboard layout. */
    val hasLayoutSoundTheme: Boolean
        get() = layoutSoundTheme.isNotEmpty()

    fun switchEffect(name: String) {
        val effect = getEffect(name)
        if (effect == null) {
            Timber.w("Unknown sound effect '$name'")
            return
        }
        activeSoundEffect = effect
        soundEffectPref = name
        InputFeedbackManager.reloadSoundEffects()
    }

    /**
     * Applies the sound theme bound to the active keyboard layout.
     * An empty [name] restores the sound theme selected by the user.
     */
    fun applyLayoutSoundTheme(name: String) {
        if (name == layoutSoundTheme) return

        val effect = name.takeIf { it.isNotEmpty() }?.let { getEffect(it) }
        if (name.isNotEmpty() && effect == null) {
            Timber.w("Unknown keyboard sound theme '$name', fallback to user preference")
            layoutSoundTheme = ""
            activeSoundEffect = getEffect(soundEffectPref)
            InputFeedbackManager.reloadSoundEffects()
            return
        }

        layoutSoundTheme = name
        activeSoundEffect = effect ?: getEffect(soundEffectPref)
        InputFeedbackManager.reloadSoundEffects()
    }

    fun init() {
        if (activeSoundEffect != null) return
        activeSoundEffect = getEffect(soundEffectPref) ?: return
    }

    var activeSoundEffect: SoundEffect? = null
        private set

    val activeAudioPaths: List<String>
        get() {
            return activeSoundEffect?.let { e ->
                val subPath = e.folder
                e.sound.map { name ->
                    userDir.resolve(subPath).resolve(name).path
                }
            } ?: listOf()
        }

    fun getAllSoundEffects(): List<SoundEffect> = userEffects
}
