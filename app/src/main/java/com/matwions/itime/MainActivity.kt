package com.matwions.itime

import android.Manifest
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF211B3A)
private val Purple = Color(0xFF7657E8)
private val Lavender = Color(0xFFEDE8FF)
private val Muted = Color(0xFF8B849F)
private data class Task(val id: Long, val title: String, val time: Long, val done: Boolean)

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { ITimeApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ITimeApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("itime", Context.MODE_PRIVATE) }
    var tasks by remember { mutableStateOf(loadTasks(prefs)) }
    var showAdd by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var newTitle by remember { mutableStateOf("") }
    var chosenTime by remember { mutableLongStateOf(System.currentTimeMillis() + 3600000) }
    var userName by remember { mutableStateOf(prefs.getString("name", "Мій день") ?: "Мій день") }

    fun save() {
        val array = JSONArray()
        tasks.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("time", it.time).put("done", it.done)) }
        prefs.edit().putString("tasks", array.toString()).apply()
    }
    fun addTask() {
        if (newTitle.isNotBlank()) {
            val task = Task(System.currentTimeMillis(), newTitle.trim(), chosenTime, false)
            tasks = (tasks + task).sortedBy { it.time }
            save()
            scheduleReminder(context, task)
            newTitle = ""
            showAdd = false
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Purple, background = Color(0xFFF8F7FC), surface = Color.White, onBackground = Ink, onSurface = Ink)) {
        Scaffold(
            containerColor = Color(0xFFF8F7FC),
            floatingActionButton = {
                FloatingActionButton(onClick = { showAdd = true }, containerColor = Purple, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) { Icon(Icons.Rounded.Add, contentDescription = "Додати справу") }
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Rounded.Today, null) }, label = { Text("Сьогодні") })
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Rounded.CalendarMonth, null) }, label = { Text("План") })
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Rounded.Person, null) }, label = { Text("Профіль") })
                }
            }
        ) { padding ->
            when (selectedTab) {
                0 -> HomeScreen(Modifier.padding(padding), userName, tasks, onAdd = { showAdd = true }, onToggle = { task ->
                    tasks = tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it }; save()
                })
                1 -> PlannerScreen(Modifier.padding(padding), tasks)
                else -> ProfileScreen(Modifier.padding(padding), userName, onName = { userName = it; prefs.edit().putString("name", it).apply() })
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Нова справа", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Назва справи") }, singleLine = true, shape = RoundedCornerShape(16.dp))
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = chosenTime }
                        DatePickerDialog(context, { _, y, m, d ->
                            c.set(y, m, d)
                            TimePickerDialog(context, { _, h, min -> c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min); chosenTime = c.timeInMillis }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
                        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Schedule, null); Spacer(Modifier.width(8.dp))
                        Text(SimpleDateFormat("dd MMM, HH:mm", Locale("uk")).format(Date(chosenTime)))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { addTask() }) { Text("Зберегти") } },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Скасувати") } },
            shape = RoundedCornerShape(26.dp)
        )
    }
}

@Composable
private fun HomeScreen(modifier: Modifier, name: String, tasks: List<Task>, onAdd: () -> Unit, onToggle: (Task) -> Unit) {
    val done = tasks.count { it.done }
    val today = SimpleDateFormat("EEEE, d MMMM", Locale("uk")).format(Date()).replaceFirstChar { it.uppercase() }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(today, color = Muted, fontSize = 13.sp)
                    Text("Привіт, $name ✨", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Person, null, tint = Purple, modifier = Modifier.size(27.dp)) }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFF7960EA), Color(0xFF9A7CF5), Color(0xFFB5A4FF)))).padding(22.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ТВІЙ ЧАС — ТВОЇ ПРАВИЛА", color = Color.White.copy(alpha = .8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
                    Text("$done із " + tasks.size + " справ виконано сьогодні", color = Color.White.copy(alpha = .9f))
                    LinearProgressIndicator(progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Color.White, trackColor = Color.White.copy(alpha = .25f))
                }
            }
        }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Text("Мій розклад", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); TextButton(onClick = onAdd) { Text("Додати +", color = Purple) } } }
        if (tasks.isEmpty()) item { EmptyState(onAdd) }
        items(tasks, key = { it.id }) { task -> TaskCard(task) { onToggle(task) } }
    }
}

@Composable
private fun TaskCard(task: Task, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Lavender), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.NotificationsActive, null, tint = Purple) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(task.title, fontWeight = FontWeight.SemiBold, color = if (task.done) Muted else Ink)
            Text(SimpleDateFormat("dd MMM • HH:mm", Locale("uk")).format(Date(task.time)), color = Muted, fontSize = 12.sp)
        }
        Checkbox(checked = task.done, onCheckedChange = { onClick() }, colors = CheckboxDefaults.colors(checkedColor = Purple))
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Rounded.EventNote, null, tint = Purple, modifier = Modifier.size(38.dp))
        Text("Поки що планів немає", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Додай першу справу та звільни голову від зайвого.", color = Muted)
        Button(onClick = onAdd, shape = RoundedCornerShape(14.dp)) { Text("Створити план") }
    }
}

@Composable
private fun PlannerScreen(modifier: Modifier, tasks: List<Task>) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Планувальник", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Усі твої заплановані справи", color = Muted)
        if (tasks.isEmpty()) EmptyState {}
        else tasks.groupBy { SimpleDateFormat("EEEE, d MMMM", Locale("uk")).format(Date(it.time)) }.forEach { (day, dayTasks) ->
            Text(day.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, color = Purple)
            dayTasks.forEach { TaskCard(it) {} }
        }
    }
}

@Composable
private fun ProfileScreen(modifier: Modifier, name: String, onName: (String) -> Unit) {
    var editing by remember(name) { mutableStateOf(name) }
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(104.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Purple, Color(0xFFB5A4FF)))), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(58.dp)) }
        Text("Твій профіль", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        OutlinedTextField(value = editing, onValueChange = { editing = it }, label = { Text("Твоє ім'я") }, shape = RoundedCornerShape(16.dp), singleLine = true)
        Button(onClick = { onName(editing) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) { Text("Зберегти профіль") }
        Text("iTime • Твій особистий простір часу", color = Muted, fontSize = 12.sp)
    }
}

private fun loadTasks(prefs: android.content.SharedPreferences): List<Task> = try {
    val a = JSONArray(prefs.getString("tasks", "[]"))
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Task(o.getLong("id"), o.getString("title"), o.getLong("time"), o.optBoolean("done"))
    }.sortedBy { it.time }
} catch (_: Exception) { emptyList() }

private fun scheduleReminder(context: Context, task: Task) {
    if (task.time <= System.currentTimeMillis()) return
    val intent = Intent(context, ReminderReceiver::class.java).putExtra("title", task.title)
    val pending = PendingIntent.getBroadcast(context, task.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarm.set(AlarmManager.RTC_WAKEUP, task.time, pending)
}
