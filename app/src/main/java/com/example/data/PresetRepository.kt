package com.example.data

import android.content.Context
import com.example.model.ChannelState
import com.example.model.ChannelType
import com.example.model.MasterState
import com.example.model.MixerPreset
import com.example.model.VirtualCableState
import org.json.JSONArray
import org.json.JSONObject

class PresetRepository(context: Context) {
    private val prefs = context.getSharedPreferences("mixlive_presets_prefs", Context.MODE_PRIVATE)

    fun getAllPresets(): List<MixerPreset> {
        return builtInScenes() + loadCustomPresets()
    }

    fun builtInScenes(): List<MixerPreset> {
        val baseCh1 = ChannelState(
            id = 1,
            type = ChannelType.VOCAL_1,
            shortTitle = "CH 1",
            fullLabel = "CH 1: KARAOKE",
            inputLabel = "MIC 1 USB-L",
            gain = 1.12f,
            eqHigh = 2.5f,
            eqMid = 1.0f,
            eqLow = -1.5f,
            eqBands = listOf(-2.0f, -1.0f, -1.5f, 0.5f, 2.0f, 2.5f, 2.0f),
            noiseGateEnabled = true,
            hpfEnabled = true,
            compAmount = 0.45f,
            reverbSend = 0.12f,
            echoSend = 0.0f,
            deEsserAmount = 0.38f,
            pan = 0f,
            fader = 0.80f,
            sidechainAmount = 0.55f,
            sidechainEnabled = true
        )
        val baseCh2 = ChannelState(
            id = 2,
            type = ChannelType.VOCAL_2,
            shortTitle = "CH 2",
            fullLabel = "CH 2: NGOBROL",
            inputLabel = "MIC 2 USB-R",
            gain = 1.08f,
            eqHigh = 1.8f,
            eqMid = 1.5f,
            eqLow = -1.0f,
            eqBands = listOf(-2.0f, -0.5f, -1.0f, 1.5f, 2.0f, 1.5f, 1.0f),
            noiseGateEnabled = true,
            hpfEnabled = true,
            compAmount = 0.40f,
            reverbSend = 0.08f,
            echoSend = 0.0f,
            deEsserAmount = 0.35f,
            pan = 0f,
            fader = 0.78f,
            sidechainAmount = 0.0f,
            sidechainEnabled = false
        )
        val baseCh3 = ChannelState(
            id = 3,
            type = ChannelType.YOUTUBE_CAPTURE,
            shortTitle = "CH 3",
            fullLabel = "CH 3: YOUTUBE",
            inputLabel = "SYS AUDIO",
            gain = 1.0f,
            eqHigh = 0.5f,
            eqMid = -0.5f,
            eqLow = 1.5f,
            eqBands = listOf(1.5f, 1.0f, -0.5f, -0.5f, 0.0f, 0.5f, 1.0f),
            hpfEnabled = false,
            fader = 0.74f,
            sidechainAmount = 0.60f,
            sidechainEnabled = true
        )
        val baseCh4 = ChannelState(
            id = 4,
            type = ChannelType.SUB_MIX_BUS,
            shortTitle = "CH 4",
            fullLabel = "CH 4: SUB-MIX",
            inputLabel = "BUS 1+2+3",
            gain = 1.0f,
            eqHigh = 1.0f,
            eqMid = 0.0f,
            eqLow = 1.0f,
            eqBands = listOf(1.0f, 0.5f, -0.5f, 0.0f, 0.5f, 1.0f, 1.5f),
            compAmount = 0.35f,
            fader = 0.80f,
            sidechainAmount = 0.60f,
            sidechainEnabled = true
        )
        val baseMaster = MasterState(
            limiterThresholdDb = -0.5f,
            warmthEnabled = true,
            subwooferEnabled = true,
            subwooferLevel = 0.42f,
            subwooferFreqHz = 95f,
            directMonitorEnabled = false,
            masterFader = 0.84f
        )

        return listOf(
            MixerPreset(
                id = "scene_pop_studio",
                name = "POP STUDIO",
                isBuiltIn = true,
                ch1 = baseCh1,
                ch2 = baseCh2,
                ch3 = baseCh3,
                ch4 = baseCh4,
                master = baseMaster
            ),
            MixerPreset(
                id = "scene_karaoke_live",
                name = "KARAOKE LIVE",
                isBuiltIn = true,
                ch1 = baseCh1.copy(
                    reverbSend = 0.62f,
                    echoSend = 0.44f,
                    compAmount = 0.55f,
                    eqBands = listOf(-2.0f, -0.5f, -1.0f, 1.0f, 2.5f, 3.5f, 3.0f)
                ),
                ch2 = baseCh2.copy(reverbSend = 0.38f, echoSend = 0.25f),
                ch3 = baseCh3.copy(
                    fader = 0.76f,
                    eqBands = listOf(2.0f, 1.5f, -1.0f, -1.0f, 0.0f, 1.0f, 1.5f),
                    sidechainAmount = 0.50f,
                    sidechainEnabled = true
                ),
                ch4 = baseCh4.copy(sidechainAmount = 0.50f, sidechainEnabled = true),
                master = baseMaster.copy(warmthEnabled = true, subwooferEnabled = true, subwooferLevel = 0.52f, subwooferFreqHz = 95f)
            ),
            MixerPreset(
                id = "scene_podcast_ngobrol",
                name = "PODCAST PRO",
                isBuiltIn = true,
                ch1 = baseCh1.copy(
                    reverbSend = 0.04f,
                    echoSend = 0f,
                    compAmount = 0.60f,
                    eqBands = listOf(-3.0f, -1.0f, -1.5f, 2.0f, 3.0f, 1.5f, 1.0f),
                    sidechainAmount = 0.75f,
                    sidechainEnabled = true
                ),
                ch2 = baseCh2.copy(
                    reverbSend = 0.04f,
                    echoSend = 0f,
                    compAmount = 0.60f,
                    eqBands = listOf(-3.0f, -1.0f, -1.5f, 2.0f, 3.0f, 1.5f, 1.0f)
                ),
                ch3 = baseCh3.copy(
                    fader = 0.58f,
                    sidechainAmount = 0.85f,
                    sidechainEnabled = true
                ),
                ch4 = baseCh4.copy(sidechainAmount = 0.85f, sidechainEnabled = true),
                master = baseMaster.copy(
                    warmthEnabled = true,
                    subwooferEnabled = false,
                    subwooferLevel = 0.20f,
                    subwooferFreqHz = 80f,
                    limiterThresholdDb = -1.5f
                )
            ),
            MixerPreset(
                id = "scene_club_warm",
                name = "WARM PUNCH",
                isBuiltIn = true,
                ch1 = baseCh1.copy(
                    compAmount = 0.58f,
                    eqBands = listOf(1.5f, 2.0f, 0.0f, 0.5f, 1.5f, 2.0f, 2.0f)
                ),
                ch2 = baseCh2.copy(eqBands = listOf(1.5f, 1.5f, 0.0f, 0.5f, 1.0f, 1.5f, 1.5f)),
                ch3 = baseCh3.copy(
                    fader = 0.82f,
                    eqBands = listOf(4.5f, 3.5f, 0.0f, -0.5f, 1.0f, 2.0f, 2.5f),
                    sidechainAmount = 0.70f
                ),
                ch4 = baseCh4.copy(
                    compAmount = 0.50f,
                    eqBands = listOf(2.5f, 2.0f, 0.0f, 0.0f, 1.0f, 1.5f, 2.0f),
                    sidechainAmount = 0.70f
                ),
                master = baseMaster.copy(
                    warmthEnabled = true,
                    subwooferEnabled = true,
                    subwooferLevel = 0.75f,
                    subwooferFreqHz = 105f,
                    limiterThresholdDb = -0.8f
                )
            ),
            MixerPreset(
                id = "scene_acoustic_clean",
                name = "ACOUSTIC FLAT",
                isBuiltIn = true,
                ch1 = baseCh1.copy(
                    eqBands = listOf(0f, 0f, 0f, 0f, 0.5f, 1.0f, 1.0f),
                    reverbSend = 0.22f,
                    echoSend = 0.08f,
                    compAmount = 0.25f,
                    sidechainEnabled = false
                ),
                ch2 = baseCh2.copy(
                    eqBands = listOf(0f, 0f, 0f, 0f, 0.5f, 0.5f, 0.5f),
                    reverbSend = 0.12f,
                    compAmount = 0.25f
                ),
                ch3 = baseCh3.copy(
                    eqBands = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
                    sidechainEnabled = false
                ),
                ch4 = baseCh4.copy(
                    eqBands = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
                    sidechainEnabled = false
                ),
                master = baseMaster.copy(
                    warmthEnabled = false,
                    subwooferEnabled = false,
                    subwooferLevel = 0.25f,
                    subwooferFreqHz = 85f,
                    limiterThresholdDb = -0.5f
                )
            )
        )
    }

    fun saveCustomPreset(
        name: String,
        ch1: ChannelState,
        ch2: ChannelState,
        ch3: ChannelState,
        ch4: ChannelState,
        master: MasterState
    ): MixerPreset {
        val id = "user_${System.currentTimeMillis()}"
        val preset = MixerPreset(
            id = id,
            name = name.uppercase().take(22),
            isBuiltIn = false,
            ch1 = ch1,
            ch2 = ch2,
            ch3 = ch3,
            ch4 = ch4,
            master = master
        )
        val existing = loadCustomPresets().filterNot { it.name.equals(preset.name, ignoreCase = true) }
        saveCustomList(existing + preset)
        return preset
    }

    fun deleteCustomPreset(id: String) {
        val remaining = loadCustomPresets().filterNot { it.id == id }
        saveCustomList(remaining)
    }

    private fun saveCustomList(list: List<MixerPreset>) {
        val arr = JSONArray()
        list.forEach { preset ->
            arr.put(JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("ch1", channelToJson(preset.ch1))
                put("ch2", channelToJson(preset.ch2))
                put("ch3", channelToJson(preset.ch3))
                put("ch4", channelToJson(preset.ch4))
                put("master", masterToJson(preset.master))
            })
        }
        prefs.edit().putString("custom_presets_json", arr.toString()).apply()
    }

    private fun loadCustomPresets(): List<MixerPreset> {
        val raw = prefs.getString("custom_presets_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val defaults = builtInScenes().first()
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                MixerPreset(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    isBuiltIn = false,
                    ch1 = jsonToChannel(obj.getJSONObject("ch1"), defaults.ch1),
                    ch2 = jsonToChannel(obj.getJSONObject("ch2"), defaults.ch2),
                    ch3 = jsonToChannel(obj.getJSONObject("ch3"), defaults.ch3),
                    ch4 = jsonToChannel(obj.getJSONObject("ch4"), defaults.ch4),
                    master = jsonToMaster(obj.getJSONObject("master"), defaults.master)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun channelToJson(c: ChannelState): JSONObject = JSONObject().apply {
        put("gain", c.gain.toDouble())
        put("eqHigh", c.eqHigh.toDouble())
        put("eqMid", c.eqMid.toDouble())
        put("eqLow", c.eqLow.toDouble())
        put("eqBands", JSONArray().apply {
            c.eqBands.take(7).forEach { put(it.toDouble()) }
        })
        put("noiseGateEnabled", c.noiseGateEnabled)
        put("hpfEnabled", c.hpfEnabled)
        put("compAmount", c.compAmount.toDouble())
        put("reverbSend", c.reverbSend.toDouble())
        put("echoSend", c.echoSend.toDouble())
        put("deEsserAmount", c.deEsserAmount.toDouble())
        put("pan", c.pan.toDouble())
        put("mute", c.mute)
        put("solo", c.solo)
        put("fader", c.fader.toDouble())
        put("sidechainAmount", c.sidechainAmount.toDouble())
        put("sidechainEnabled", c.sidechainEnabled)
    }

    private fun jsonToChannel(obj: JSONObject, template: ChannelState): ChannelState {
        val eqLow = obj.optDouble("eqLow", template.eqLow.toDouble()).toFloat()
        val eqMid = obj.optDouble("eqMid", template.eqMid.toDouble()).toFloat()
        val eqHigh = obj.optDouble("eqHigh", template.eqHigh.toDouble()).toFloat()
        val bandsJson = obj.optJSONArray("eqBands")
        val bands = if (bandsJson != null && bandsJson.length() == 7) {
            (0 until 7).map { i -> bandsJson.optDouble(i, 0.0).toFloat().coerceIn(-12f, 12f) }
        } else {
            listOf(eqLow, eqLow * 0.6f, eqMid * 0.4f, eqMid, eqMid * 0.5f, eqHigh * 0.7f, eqHigh)
        }
        return template.copy(
            gain = obj.optDouble("gain", template.gain.toDouble()).toFloat(),
            eqHigh = eqHigh,
            eqMid = eqMid,
            eqLow = eqLow,
            eqBands = bands,
            noiseGateEnabled = obj.optBoolean("noiseGateEnabled", template.noiseGateEnabled),
            hpfEnabled = obj.optBoolean("hpfEnabled", template.hpfEnabled),
            compAmount = obj.optDouble("compAmount", template.compAmount.toDouble()).toFloat(),
            reverbSend = obj.optDouble("reverbSend", template.reverbSend.toDouble()).toFloat(),
            echoSend = obj.optDouble("echoSend", template.echoSend.toDouble()).toFloat(),
            deEsserAmount = obj.optDouble("deEsserAmount", template.deEsserAmount.toDouble()).toFloat(),
            pan = obj.optDouble("pan", template.pan.toDouble()).toFloat(),
            mute = obj.optBoolean("mute", template.mute),
            solo = obj.optBoolean("solo", template.solo),
            fader = obj.optDouble("fader", template.fader.toDouble()).toFloat(),
            sidechainAmount = obj.optDouble("sidechainAmount", template.sidechainAmount.toDouble()).toFloat(),
            sidechainEnabled = obj.optBoolean("sidechainEnabled", template.sidechainEnabled)
        )
    }

    private fun masterToJson(m: MasterState): JSONObject = JSONObject().apply {
        put("limiterThresholdDb", m.limiterThresholdDb.toDouble())
        put("warmthEnabled", m.warmthEnabled)
        put("subwooferEnabled", m.subwooferEnabled)
        put("subwooferLevel", m.subwooferLevel.toDouble())
        put("subwooferFreqHz", m.subwooferFreqHz.toDouble())
        put("directMonitorEnabled", m.directMonitorEnabled)
        put("masterFader", m.masterFader.toDouble())
    }

    private fun jsonToMaster(obj: JSONObject, template: MasterState): MasterState = template.copy(
        limiterThresholdDb = obj.optDouble("limiterThresholdDb", template.limiterThresholdDb.toDouble()).toFloat(),
        warmthEnabled = obj.optBoolean("warmthEnabled", template.warmthEnabled),
        subwooferEnabled = obj.optBoolean("subwooferEnabled", template.subwooferEnabled),
        subwooferLevel = obj.optDouble("subwooferLevel", template.subwooferLevel.toDouble()).toFloat().coerceIn(0f, 1f),
        subwooferFreqHz = obj.optDouble("subwooferFreqHz", template.subwooferFreqHz.toDouble()).toFloat().coerceIn(60f, 130f),
        directMonitorEnabled = obj.optBoolean("directMonitorEnabled", template.directMonitorEnabled),
        masterFader = obj.optDouble("masterFader", template.masterFader.toDouble()).toFloat()
    )

    fun saveVirtualCableState(vc: VirtualCableState) {
        val json = JSONObject().apply {
            put("asioBufferFrames", vc.asioBufferFrames)
            put("monitorVocalsCh1Ch2", vc.monitorVocalsCh1Ch2)
            put("monitorSystemCh3", vc.monitorSystemCh3)
            put("monitorFxReturn", vc.monitorFxReturn)
            put("hardwareDirectBypass", vc.hardwareDirectBypass)
            put("antiFeedbackAec", vc.antiFeedbackAec)
        }
        prefs.edit().putString("virtual_cable_json", json.toString()).apply()
    }

    fun loadVirtualCableState(): VirtualCableState {
        val raw = prefs.getString("virtual_cable_json", null) ?: return VirtualCableState()
        return try {
            val obj = JSONObject(raw)
            val buf = obj.optInt("asioBufferFrames", 128).let {
                if (it == 64 || it == 128 || it == 256) it else 128
            }
            VirtualCableState(
                asioBufferFrames = buf,
                monitorVocalsCh1Ch2 = obj.optBoolean("monitorVocalsCh1Ch2", true),
                monitorSystemCh3 = obj.optBoolean("monitorSystemCh3", false),
                monitorFxReturn = obj.optBoolean("monitorFxReturn", true),
                hardwareDirectBypass = obj.optBoolean("hardwareDirectBypass", false),
                antiFeedbackAec = obj.optBoolean("antiFeedbackAec", true)
            )
        } catch (_: Exception) {
            VirtualCableState()
        }
    }
}
