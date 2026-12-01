package com.skodarim.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF090B10)
private val Panel = Color(0xFF141923)
private val Accent = Color(0xFF6577FF)
private val MainText = Color(0xFFF4F6FC)
private val Muted = Color(0xFF9AA4B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { SkodaRimApp() }
    }
}

@Composable
fun SkodaRimApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    var page by remember { mutableStateOf("chat") }
    var error by remember { mutableStateOf("") }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = MainText, onSurface = MainText
    )) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            if (user == null) {
                AuthScreen(
                    onLogin = { email, pass ->
                        auth.signInWithEmailAndPassword(email, pass)
                            .addOnSuccessListener { user = auth.currentUser; error = "" }
                            .addOnFailureListener { error = it.localizedMessage ?: "Не удалось войти" }
                    },
                    onRegister = { name, email, pass ->
                        auth.createUserWithEmailAndPassword(email, pass)
                            .addOnSuccessListener {
                                val u = auth.currentUser
                                if (u != null) {
                                    FirebaseFirestore.getInstance().collection("users").document(u.uid)
                                        .set(mapOf("name" to name, "email" to email, "createdAt" to System.currentTimeMillis()))
                                    user = u
                                    error = ""
                                }
                            }.addOnFailureListener { error = it.localizedMessage ?: "Не удалось создать аккаунт" }
                    },
                    error = error
                )
            } else {
                MainScreen(user!!.uid, user!!.email ?: "Пользователь", page,
                    onPage = { page = it },
                    onLogout = { auth.signOut(); user = null })
            }
        }
    }
}

@Composable
fun AuthScreen(onLogin: (String, String) -> Unit, onRegister: (String, String, String) -> Unit, error: String) {
    var register by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("SkodaRim", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = MainText)
        Text("ТВОЁ ПРОСТРАНСТВО ОБЩЕНИЯ", color = Accent, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(30.dp))
        if (register) Field(name, { name = it }, "Имя пользователя")
        Field(email, { email = it }, "Электронная почта", KeyboardType.Email)
        OutlinedTextField(pass, { pass = it }, label = { Text("Пароль") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
            singleLine = true, colors = fieldColors())
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF7777), modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(16.dp))
        Button(onClick = { if (register) onRegister(name.trim(), email.trim(), pass) else onLogin(email.trim(), pass) },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Text(if (register) "Создать аккаунт" else "Войти")
        }
        TextButton(onClick = { register = !register; }) {
            Text(if (register) "Уже есть аккаунт? Войти" else "Нет аккаунта? Регистрация", color = Muted)
        }
        Text("Используй действующий адрес почты. Пароль должен содержать не менее 6 символов.",
            color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, type: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = type), colors = fieldColors())
    Spacer(Modifier.height(10.dp))
}
@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MainText, unfocusedTextColor = MainText,
    focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF303847),
    focusedLabelColor = Accent, unfocusedLabelColor = Muted, cursorColor = Accent
)

data class ChatMessage(val id: String, val uid: String, val name: String, val text: String, val time: Long)

@Composable
fun MainScreen(uid: String, email: String, page: String, onPage: (String) -> Unit, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SkodaRim", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("Привет, ${email.substringBefore("@")}", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onLogout) { Icon(Icons.Default.Logout, "Выйти", tint = Muted) }
        }
        NavigationBar(containerColor = Panel) {
            NavigationBarItem(selected = page == "chat", onClick = { onPage("chat") }, icon = { Icon(Icons.Default.Chat, null) }, label = { Text("Чат") })
            NavigationBarItem(selected = page == "feed", onClick = { onPage("feed") }, icon = { Icon(Icons.Default.DynamicFeed, null) }, label = { Text("Лента") })
            NavigationBarItem(selected = page == "profile", onClick = { onPage("profile") }, icon = { Icon(Icons.Default.Person, null) }, label = { Text("Профиль") })
        }
        when (page) {
            "chat" -> GlobalChat(uid)
            "feed" -> FeedScreen(uid)
            else -> ProfileScreen(email, onLogout)
        }
    }
}

@Composable
fun GlobalChat(uid: String) {
    val db = remember { FirebaseFirestore.getInstance() }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var draft by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    LaunchedEffect(uid) {
        db.collection("users").document(uid).get().addOnSuccessListener {
            displayName = it.getString("name") ?: "Пользователь"
        }
    }
    DisposableEffect(Unit) {
        val registration = db.collection("rooms").document("general").collection("messages")
            .orderBy("time", Query.Direction.ASCENDING).limitToLast(100)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) messages = snapshot.documents.map {
                    ChatMessage(it.id, it.getString("uid") ?: "", it.getString("name") ?: "Пользователь",
                        it.getString("text") ?: "", it.getLong("time") ?: 0L)
                }
            }
        onDispose { registration.remove() }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Text("Общий чат", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Сообщения видны всем участникам", color = Muted, style = MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp)) {
            items(messages) { msg ->
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(if (msg.uid == uid) Color(0xFF202B49) else Panel, RoundedCornerShape(14.dp))
                    .padding(12.dp)) {
                    Text(msg.name, color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(msg.text, color = MainText)
                    Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.time)),
                        color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
            OutlinedTextField(draft, { if (it.length <= 1000) draft = it }, placeholder = { Text("Написать сообщение...") },
                modifier = Modifier.weight(1f), maxLines = 4, colors = fieldColors())
            IconButton(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty()) {
                    db.collection("rooms").document("general").collection("messages")
                        .add(mapOf("uid" to uid, "name" to (displayName.ifBlank { "Пользователь" }),
                            "text" to text, "time" to System.currentTimeMillis()))
                    draft = ""
                }
            }) { Icon(Icons.Default.Send, "Отправить", tint = Accent) }
        }
    }
}

@Composable
fun FeedScreen(uid: String) {
    val db = remember { FirebaseFirestore.getInstance() }
    var posts by remember { mutableStateOf(listOf<Pair<String, Map<String, Any>>>()) }
    var draft by remember { mutableStateOf("") }
    DisposableEffect(Unit) {
        val reg = db.collection("posts").orderBy("time", Query.Direction.DESCENDING).limit(50)
            .addSnapshotListener { snap, _ ->
                if (snap != null) posts = snap.documents.map { it.id to (it.data ?: emptyMap()) }
            }
        onDispose { reg.remove() }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Лента", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(draft, { if (it.length <= 1500) draft = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Что нового?") }, maxLines = 4, colors = fieldColors())
        Button(onClick = {
            if (draft.isNotBlank()) {
                db.collection("posts").add(mapOf("uid" to uid, "text" to draft.trim(), "time" to System.currentTimeMillis()))
                draft = ""
            }
        }, modifier = Modifier.align(Alignment.End)) { Text("Опубликовать") }
        LazyColumn {
            items(posts) { (_, data) ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Text("Пользователь", color = Accent, fontWeight = FontWeight.Bold)
                    Text(data["text"] as? String ?: "", modifier = Modifier.padding(top = 6.dp))
                    Text(SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(data["time"] as? Long ?: 0L)),
                        color = Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(email: String, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(36.dp))
        Icon(Icons.Default.AccountCircle, null, tint = Accent, modifier = Modifier.size(92.dp))
        Text(email.substringBefore("@"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(email, color = Muted)
        Spacer(Modifier.height(24.dp))
        Text("SkodaRim • версия 1.0", color = Muted)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onLogout) { Text("Выйти из аккаунта") }
    }
}
