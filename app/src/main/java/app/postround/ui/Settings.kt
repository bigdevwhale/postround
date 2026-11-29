package app.postround.ui

import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.postround.container
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.core.os.LocaleListCompat
import app.postround.ui.art.Buf
import app.postround.ui.components.Kind
import app.postround.ui.components.Panel
import app.postround.ui.components.PixelButton
import app.postround.ui.theme.C
import app.postround.ui.theme.T

/** The StillCraft bot: deep links file a bug or an idea for this app, or follow its releases; and the support page on the web. */
object Community {
    private const val BOT = "https://t.me/ArcaneWhisperBot?start="
    const val SLUG = "postround"
    const val BUG = "${BOT}bug_$SLUG"
    const val IDEA = "${BOT}wish_$SLUG"
    const val FOLLOW = "${BOT}f_$SLUG"
    const val CHAT = "https://t.me/+Q4gFEDk8O842OGVi"
    const val SUPPORT = "https://bigdevwhale.github.io/stillcraft/support/"
}

/** A small brass gear for the top line. */
val gearIcon: Buf by lazy {
    val b = Buf(11, 11)
    val ink = 0xFF2B1A14.toInt(); val brass = 0xFFF0C24A.toInt(); val lit = 0xFFFCE9A0.toInt()
    for (y in 0 until 11) for (x in 0 until 11) {
        val dx = x - 5.0; val dy = y - 5.0; val r = Math.hypot(dx, dy)
        val a = Math.atan2(dy, dx)
        val tooth = Math.cos(a * 8) > .25
        if (r <= 2.6 && r > 1.2 || r <= 3.6 && r > 1.2 || (tooth && r <= 5.2 && r > 1.2)) b.p(x, y, if (dx + dy < -1) lit else brass)
    }
    for (y in 0 until 11) for (x in 0 until 11) if (b.get(x, y) == 0) {
        val n = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (i, j) -> i in 0..10 && j in 0..10 && b.get(i, j).let { it == brass || it == lit } }
        if (n) b.p(x, y, ink)
    }
    b
}

@Composable
fun SettingsView() {
    val ru = ru()
    val ctx = LocalContext.current
    fun open(url: String) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(w(ru, "Настройки", "Settings"), style = T.Title)

        Text(w(ru, "язык", "language"), style = T.Eyebrow)
        val cur = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-').substringBefore(',')
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((tag, label) in listOf("" to w(ru, "Как в системе", "System"), "ru" to "Русский", "en" to "English")) {
                PixelButton(label, {
                    AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
                }, Modifier.weight(1f), kind = if (cur == tag) Kind.PRIMARY else Kind.GHOST)
            }
        }

        ReachSection()
        HealthSection()
        MoveSection()
        SaveSection()

        Text(w(ru, "сообщество", "community"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
        Text(w(ru, "Игра делается вместе с теми, кто в неё играет. Всё идёт через бота StillCraft в Telegram.",
            "The game is made together with the people who play it. It all goes through the StillCraft bot on Telegram."), style = T.Small)
        for ((icon, label, url) in listOf(
            Triple("🐞", w(ru, "Сообщить об ошибке", "Report a bug"), Community.BUG),
            Triple("💡", w(ru, "Предложить идею", "Suggest an idea"), Community.IDEA),
            Triple("🔔", w(ru, "Подписаться на обновления", "Follow updates"), Community.FOLLOW),
            Triple("💬", w(ru, "Чат StillCraft", "StillCraft chat"), Community.CHAT),
            Triple("❤️", w(ru, "Поддержать «До востребования»", "Support Poste Restante"), Community.SUPPORT),
        )) {
            Panel(Modifier.fillMaxWidth(), fill = C.paper, onClick = { open(url) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(icon, style = T.Heading, modifier = Modifier.width(34.dp))
                    Text(label, style = T.Body, modifier = Modifier.weight(1f))
                    Text("›", style = T.Heading.copy(color = C.green))
                }
            }
        }

        Text(w(ru, "об игре", "about"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
        Text(w(ru,
            "Карта района — © участники OpenStreetMap, тайлы OpenFreeMap. Погода — MET Norway (yr.no).\nРисунки, письма и жильцы сделаны для «До востребования».",
            "District map © OpenStreetMap contributors, tiles by OpenFreeMap. Weather by MET Norway (yr.no).\nPictures, letters and residents were made for Poste Restante."), style = T.Small)
    }
}

/** Moving house (#5): the round is drawn again around where the player stands, and nothing earned is lost. */
/** How far from home mail goes (#28, #14, #18). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ReachSection() {
    val ru = ru()
    val c = LocalContext.current.container
    c.version.collectAsState().value
    val s = c.state ?: return
    Text(w(ru, "как далеко носить", "how far to go"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
    Text(w(ru, "Обычно участок растёт вместе с опытом: сначала 300 метров вокруг дома, потом дальше. Можно оставить его поменьше. Почта, которая уже лежит в сумке для дальних домов, найдёт адрес поближе.",
        "Usually the round grows with experience: 300 metres round home at first, then farther. You can keep it smaller. Mail already in the bag for far houses finds an address nearer."), style = T.Small)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((m, label) in listOf(0 to w(ru, "Растёт с опытом", "Grows"), 300 to w(ru, "300 м", "300 m"), 500 to w(ru, "500 м", "500 m"), 800 to w(ru, "800 м", "800 m"))) {
            PixelButton(label, { if (s.reach != m) c.setReach(m) }, kind = if (s.reach == m) Kind.PRIMARY else Kind.GHOST)
        }
    }
    if (s.reach == 0) Text(w(ru, "Сейчас участок – около ${c.game.radius(s).toInt()} м вокруг дома.", "The round is now about ${c.game.radius(s).toInt()} m round home."), style = T.Small)
}

@Composable
private fun MoveSection() {
    val ru = ru()
    val c = LocalContext.current.container
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var sure by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var error by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val here = c.here.collectAsState().value
    Text(w(ru, "переезд", "moving house"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
    Text(w(ru, "Переехали в другой район или город? Встаньте у новой парадной и нажмите кнопку: участок нарисуется заново. Истории, марки улиц, журнал и письма в «До востребования» останутся, а почта из сумки найдёт новые адреса.",
        "Moved to another part of town, or another town? Stand at your new door and tap the button: the round is drawn again. Stories, street stamps, the journal and the Poste Restante letters stay, and the mail in the bag finds new addresses."), style = T.Small)
    if (error.isNotEmpty()) Text(error, style = T.Small.copy(color = C.red))
    PixelButton(
        when { busy -> w(ru, "Рисуем новый участок…", "Drawing the new round…"); here == null -> w(ru, "Ждём, где вы", "Waiting for your position")
            sure -> w(ru, "Точно переезжаем сюда?", "Move here for sure?"); else -> w(ru, "Переехать сюда", "Move here") },
        {
            val at = here ?: return@PixelButton
            if (busy) return@PixelButton
            if (!sure) { sure = true; return@PixelButton }
            busy = true; error = ""
            scope.launch {
                runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { c.move(at) } }
                    .onFailure { error = w(ru, "Карта не загрузилась. Проверьте интернет и попробуйте ещё раз.", "The map didn't load. Check the connection and try again.") }
                busy = false; sure = false
            }
        }, Modifier.fillMaxWidth(), kind = if (sure) Kind.LAMP else Kind.GHOST,
    )
}

/** Where the steps come from, as in Lipovka: the phone's own step counter, or Health Connect (health apps, watches, bands). */
@Composable
private fun HealthSection() {
    val ru = ru()
    val ctx = LocalContext.current
    val c = ctx.container
    val s = c.state ?: return
    var health by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(s.healthFrom >= 0) }
    var allowed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    var sensorOk by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(c.sensor.allowed) }
    var note by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { allowed = c.health.allowed() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun usePhone() {
        s.healthFrom = -1; s.counter = -1; health = false; note = null; c.changed()
        scope.launch { c.readSensor() }
    }
    fun useHealth() {
        s.healthFrom = java.time.LocalDate.now().minusDays(7).toEpochDay(); health = true; note = null; c.changed()
        scope.launch { c.syncHealth() }
    }
    val askSensor = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        sensorOk = ok
        if (ok) usePhone() else note = w(ru, "Без разрешения «Физическая активность» шагомер телефона не читается.", "Without the Physical activity permission the phone's step counter can't be read.")
    }
    val askHealth = androidx.activity.compose.rememberLauncherForActivityResult(app.postround.work.HealthSteps.requestContract()) { got ->
        allowed = app.postround.work.HealthSteps.READ in got
        if (allowed == true) useHealth() else note = w(ru, "Health Connect не дал доступ к шагам.", "Health Connect didn't allow the steps.")
    }
    fun pickPhone() {
        when {
            !c.sensor.present -> note = w(ru, "В этом телефоне нет шагомера. Подойдёт Health Connect.", "This phone has no step counter. Health Connect will do.")
            !c.sensor.allowed && android.os.Build.VERSION.SDK_INT >= 29 -> askSensor.launch(android.Manifest.permission.ACTIVITY_RECOGNITION)
            else -> usePhone()
        }
    }
    fun pickHealth() {
        when {
            c.health.available -> askHealth.launch(setOf(app.postround.work.HealthSteps.READ))
            c.health.installable -> { note = w(ru, "Сначала установите Health Connect.", "Install Health Connect first."); runCatching { ctx.startActivity(c.health.storeIntent()) } }
            else -> note = w(ru, "Health Connect на этом телефоне недоступен.", "Health Connect isn't available on this phone.")
        }
    }
    Text(w(ru, "шаги", "steps"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
    Text(w(ru,
        "Утренняя сумка — по тому, сколько вы на самом деле ходите, даже в дни без обхода. Шаги считает шагомер телефона или Health Connect (Mi Fitness, Samsung Health, Google Fit, часы, браслеты). Письма всё равно вручаются только у двери, по GPS.",
        "The morning bag follows how much you really walk, even on days without the round. Steps come from the phone's own counter or from Health Connect (Mi Fitness, Samsung Health, Google Fit, watches, bands). Mail is still handed over only at the door, by GPS."), style = T.Small)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(w(ru, "Шагомер телефона", "Phone's counter"), { pickPhone() }, Modifier.weight(1f), kind = if (!health) Kind.PRIMARY else Kind.GHOST)
        PixelButton("Health Connect", { pickHealth() }, Modifier.weight(1f), kind = if (health) Kind.PRIMARY else Kind.GHOST)
    }
    val today = s.log.firstOrNull { it.day == java.time.LocalDate.now().toEpochDay() }?.steps ?: -1
    val bad = note != null || (health && allowed == false) || (!health && (!sensorOk || !c.sensor.present))
    val status = note ?: when {
        health && allowed == false -> w(ru, "Доступ к шагам закрыт в Health Connect. Нажмите «Health Connect», чтобы открыть.", "Access to steps is closed in Health Connect. Tap Health Connect to open it.")
        health -> w(ru, "Шаги берутся из Health Connect.", "Steps come from Health Connect.")
        !c.sensor.present -> w(ru, "В этом телефоне нет шагомера. Подойдёт Health Connect.", "This phone has no step counter. Health Connect will do.")
        !sensorOk -> w(ru, "Шагомеру нужно разрешение «Физическая активность». Нажмите «Шагомер телефона».", "The counter needs the Physical activity permission. Tap Phone's counter.")
        else -> w(ru, "Шаги считает сам телефон, даже когда игра закрыта.", "The phone counts the steps itself, even with the game closed.")
    }
    Text(status, style = T.Small.copy(color = if (bad) C.red else C.green))
    if (today >= 0) Text(w(ru, "Сегодня: %,d шагов", "Today: %,d steps").format(today).replace(',', ' '), style = T.Body.copy(color = C.green))
}

/** The save as a file (#23, #16): to keep, to take to another phone, to mend by hand if it ever comes to that. */
@Composable
private fun SaveSection() {
    val ru = ru()
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var note by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<String, Boolean>?>(null) }
    var pending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Uri?>(null) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val save = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        note = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { it.write(c.backup().toByteArray()) } }
            .fold({ w(ru, "Сохранено. Храните файл где-нибудь вне телефона.", "Saved. Keep the file somewhere off the phone.") to true }, { w(ru, "Не получилось сохранить файл.", "Couldn't save the file.") to false })
    }
    val load = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> pending = uri }
    Text(w(ru, "сохранение", "the save"), style = T.Eyebrow, modifier = Modifier.padding(top = 6.dp))
    Text(w(ru, "Весь прогресс — сумка, истории, марки, журнал, шкатулка — в одном файле. Пригодится для нового телефона. Файл обычный, текстовый (JSON): при нужде его можно поправить.",
        "All the progress — the bag, the stories, the stamps, the journal, the box — in one file. Handy for a new phone. It's a plain text file (JSON) that can be mended by hand if needed."), style = T.Small)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PixelButton(w(ru, "Сохранить", "Save"), { save.launch("postround-" + java.time.LocalDate.now() + ".json") }, Modifier.weight(1f), kind = Kind.GHOST)
        PixelButton(if (busy) w(ru, "Загружаем…", "Loading…") else w(ru, "Загрузить", "Load"), { if (!busy) load.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, Modifier.weight(1f), kind = Kind.GHOST)
    }
    pending?.let { uri ->
        Panel(Modifier.fillMaxWidth().padding(top = 6.dp), fill = C.lamp) {
            Text(w(ru, "Загрузить сохранение вместо этой игры? Нынешний прогресс заменится тем, что в файле.", "Load the save in place of this game? The progress now is replaced by the file's."), style = T.Body)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton(w(ru, "Загрузить", "Load it"), {
                    pending = null; busy = true; note = null
                    scope.launch {
                        val text = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } } }.getOrNull()
                        note = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { c.restore(text ?: error("unreadable")) } }
                            .fold({ w(ru, "Готово: игра загружена из файла.", "Done: the game is loaded from the file.") to true },
                                { e -> (if (e is IllegalArgumentException || e is org.json.JSONException) w(ru, "Это не файл сохранения «До востребования».", "That isn't a Poste Restante save file.")
                                        else w(ru, "Не получилось: проверьте интернет — карту района нужно загрузить заново.", "It didn't work: check the connection, the district map has to be downloaded again.")) to false })
                        busy = false
                    }
                }, Modifier.weight(1f), kind = Kind.LAMP)
                PixelButton(w(ru, "Отмена", "Cancel"), { pending = null }, Modifier.weight(1f), kind = Kind.GHOST)
            }
        }
    }
    note?.let { (t, ok) -> Text(t, style = T.Small.copy(color = if (ok) C.green else C.red)) }
}
