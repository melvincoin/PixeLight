package nl.linkedtoday.pixellight

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import org.json.JSONObject

enum class Appearance(val title: Int) {
    SYSTEM(R.string.follow_system), LIGHT(R.string.light_mode),
    DARK(R.string.dark_mode), BLACK(R.string.black_mode)
}

fun parseLedColor(input: String): Int? {
    val value = input.trim().removePrefix("#")
    if (value.matches(Regex("[a-fA-F0-9]{6}"))) return value.toInt(16) or 0xff000000.toInt()
    val rgb = value.split(",").map { it.trim().toIntOrNull() ?: return null }
    if (rgb.size != 3 || rgb.any { it !in 0..255 }) return null
    return (255 shl 24) or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
}

fun Ambient.paint(mask: Int, shade: Int) = copy(
    perLed = perLed.mapIndexed { i, previous -> if (mask and (1 shl i) != 0) shade else previous }
)

fun visibleRules(rules: List<AppRule>, search: String, enabledOnly: Boolean) = rules.filter {
    (!enabledOnly || it.enabled) && listOf(it.pkg, it.label, it.conversationName.orEmpty())
        .any { field -> field.contains(search.trim(), ignoreCase = true) }
}

val lookSaver = Saver<Ambient, String>(
    save = { it.toPrefsJson().toString() },
    restore = { Ambient.fromJson(JSONObject(it)) },
)

/** UI preferences stay outside the transport and renderer store. */
class Studio(context: Context) {
    private val prefs = context.getSharedPreferences("studio", Context.MODE_PRIVATE)
    var appearance by mutableStateOf(Appearance.entries.firstOrNull {
        it.name == prefs.getString("theme", null)
    } ?: Appearance.SYSTEM)
        private set
    var motion by mutableStateOf(prefs.getBoolean("motion", true))
        private set
    var step by mutableIntStateOf(prefs.getInt("step", 0))
        private set
    var favorites by mutableStateOf(prefs.getStringSet("favorites", setOf("comet", "wave", "rainbow")).orEmpty().toSet())
        private set
    var defaults by mutableStateOf(prefs.getString("defaults", null)?.let {
        runCatching { Ambient.fromJson(JSONObject(it)) }.getOrNull()
    } ?: Ambient())
        private set
    var duration by mutableIntStateOf(prefs.getInt("duration", 4000).coerceIn(500, 10000))
        private set

    fun appearance(value: Appearance) {
        appearance = value
        prefs.edit().putString("theme", value.name).apply()
    }

    fun animate(value: Boolean) {
        motion = value
        prefs.edit().putBoolean("motion", value).apply()
    }

    fun advance(value: Int) {
        step = value
        prefs.edit().putInt("step", value).apply()
    }

    fun favorite(key: String) {
        favorites = toggleFavorite(favorites, key)
        prefs.edit().putStringSet("favorites", favorites).apply()
    }

    fun configure(look: Ambient, time: Int) {
        defaults = look
        duration = time.coerceIn(500, 10000)
        prefs.edit().putString("defaults", look.toPrefsJson().toString()).putInt("duration", duration).apply()
    }
}

internal fun toggleFavorite(previous: Set<String>, key: String) =
    if (key in previous) previous - key else previous + key

val LocalStudio = staticCompositionLocalOf<Studio> { error("Studio missing") }


internal fun restoredTab(index: Int) = Tab.entries.getOrNull(index) ?: Tab.LIVE

internal fun decodePresets(raw: String): List<Preset> {
    require(raw.length <= 1_000_000)
    val array = JSONObject(raw).getJSONArray("presets")
    require(array.length() <= 500)
    return List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val cfg = item.getJSONObject("ambient")
        require(Pattern.entries.any { it.key == cfg.getString("pattern") })
        val preset = Preset.fromJson(item)
        require(preset.name.isNotBlank() && preset.name.length <= 128)
        with(preset.ambient) {
            require(brightness in 0f..1f && speedMs in 100..10000)
            require(randomSaturation in 0f..1f && randomIntervalMs in 50..60000)
            require(rotateMs in 0..60000)
            if (pattern == Pattern.CUSTOM) require(cfg.getJSONArray("perLed").length() == LED_COUNT)
        }
        preset
    }
}
