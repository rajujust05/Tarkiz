package com.tarkiz.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        // অ্যাপ খুললে মাস্টার সুইচ অন থাকলে সার্ভিস নিশ্চিত করা
        if (Store.isMasterOn(this)) startLockService(this)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

fun startLockService(c: Context) {
    ContextCompat.startForegroundService(c, Intent(c, LockService::class.java))
}

fun fmt(min: Int): String {
    val h24 = min / 60
    val m = min % 60
    val ampm = if (h24 < 12) "AM" else "PM"
    val h = if (h24 % 12 == 0) 12 else h24 % 12
    return String.format("%d:%02d %s", h, m, ampm)
}

fun pickTime(ctx: Context, initial: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, initial / 60, initial % 60, false).show()
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val activity = ctx as ComponentActivity

    var schedules by remember { mutableStateOf(Store.load(ctx)) }
    var master by remember { mutableStateOf(Store.isMasterOn(ctx)) }
    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var showAdd by remember { mutableStateOf(false) }
    val prayers = remember { PrayerHelper.today() }

    DisposableEffect(Unit) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                canOverlay = Settings.canDrawOverlays(ctx)
                schedules = Store.load(ctx)
            }
        }
        activity.lifecycle.addObserver(obs)
        onDispose { activity.lifecycle.removeObserver(obs) }
    }

    fun update(list: List<Schedule>) {
        schedules = list
        Store.save(ctx, list)
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Tarkiz", style = MaterialTheme.typography.headlineMedium) }

        if (!canOverlay) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("লক স্ক্রিন দেখানোর জন্য \"অন্য অ্যাপের ওপরে দেখানো\" অনুমতি দরকার।")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${ctx.packageName}")
                                )
                            )
                        }) { Text("অনুমতি দিন") }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("লক সিস্টেম চালু", style = MaterialTheme.typography.titleMedium)
                        Text("বন্ধ থাকলে কোনো শিডিউলই কাজ করবে না")
                    }
                    Switch(
                        checked = master,
                        enabled = canOverlay,
                        onCheckedChange = {
                            master = it
                            Store.setMaster(ctx, it)
                            if (it) startLockService(ctx)
                            else ctx.stopService(Intent(ctx, LockService::class.java))
                        }
                    )
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "আমার শিডিউল",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { showAdd = true }) { Text("+ নতুন") }
            }
        }

        if (schedules.isEmpty()) {
            item { Text("এখনো কোনো শিডিউল নেই।") }
        }

        items(schedules, key = { it.id }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text("${fmt(s.startMin)} – ${fmt(s.endMin)}")
                        TextButton(onClick = { update(schedules.filter { it.id != s.id }) }) {
                            Text("মুছুন")
                        }
                    }
                    Switch(
                        checked = s.enabled,
                        onCheckedChange = { on ->
                            update(schedules.map { if (it.id == s.id) it.copy(enabled = on) else it })
                        }
                    )
                }
            }
        }

        item {
            Text(
                "আজকের সালাতের সময় (সাজেশন)",
                style = MaterialTheme.typography.titleLarge
            )
        }
        items(prayers, key = { it.first }) { (name, min) ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                        Text("${fmt(min)} থেকে ২০ মিনিট লক")
                    }
                    OutlinedButton(onClick = {
                        update(
                            schedules + Schedule(
                                System.nanoTime(),
                                "$name সালাত",
                                min,
                                (min + 20) % 1440
                            )
                        )
                    }) { Text("যোগ করুন") }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        AddDialog(
            onDismiss = { showAdd = false },
            onAdd = {
                update(schedules + it)
                showAdd = false
            }
        )
    }
}

@Composable
fun AddDialog(onDismiss: () -> Unit, onAdd: (Schedule) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(13 * 60) }
    var end by remember { mutableStateOf(13 * 60 + 30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন শিডিউল") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("নাম") },
                    singleLine = true
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { pickTime(ctx, start) { start = it } }) {
                    Text("শুরু: ${fmt(start)}")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { pickTime(ctx, end) { end = it } }) {
                    Text("শেষ: ${fmt(end)}")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val dur = (end - start + 1440) % 1440
                if (dur == 0 || dur > 180) {
                    Toast.makeText(ctx, "সর্বোচ্চ ৩ ঘণ্টার শিডিউল দেওয়া যাবে", Toast.LENGTH_LONG).show()
                } else {
                    onAdd(Schedule(System.nanoTime(), name.ifBlank { "লক" }, start, end))
                }
            }) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
