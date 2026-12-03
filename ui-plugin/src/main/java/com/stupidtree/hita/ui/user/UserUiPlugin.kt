package com.stupidtree.hita.ui.user

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Button
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.stupidtree.hita.api.ComposeUiPlugin
import com.stupidtree.hita.api.PluginUiHost
import com.stupidtree.component.data.DataState
import com.stupidtree.hita.api.UserProfileService
import com.stupidtree.hita.api.UserProfileSnapshot

class UserUiPlugin : ComposeUiPlugin {
    override val id = "com.stupidtree.hita.ui.user"
    override val displayName = "个人主页"
    override val requiresApi = 7

    override fun createView(context: Context, host: PluginUiHost): View = ComposeView(context).apply {
        setContent { MaterialTheme { ProfileScreen(host.service(UserProfileService.KEY)) } }
    }
}

@Composable
private fun ProfileScreen(service: UserProfileService?) {
    if (service == null) {
        Text("未安装 user T1 core", modifier = Modifier.padding(24.dp))
        return
    }
    var profile by remember { mutableStateOf<UserProfileSnapshot?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(refresh) {
        val observer = Observer<UserProfileSnapshot?> { profile = it }
        service.current().observeForever(observer)
        onDispose { }
    }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("个人主页", style = MaterialTheme.typography.h5)
        val current = profile
        if (current == null) {
            Text("未登录", Modifier.padding(vertical = 12.dp))
            OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("密码") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Button(
                onClick = {
                    loading = true; error = null
                    service.login(username.trim(), password).observeOnce { state ->
                        loading = false
                        if (state.state == DataState.STATE.SUCCESS && state.data == true) refresh++
                        else error = state.message ?: "登录失败"
                    }
                },
                enabled = !loading,
                modifier = Modifier.padding(top = 8.dp),
            ) { Text(if (loading) "登录中…" else "登录") }
            error?.let { Text("错误：$it") }
        } else {
            Text(current.nickname ?: current.username ?: current.id, style = MaterialTheme.typography.h6)
            current.studentId?.let { Text("学号：$it") }
            current.school?.let { Text("学校：$it") }
            current.signature?.let { Text(it, Modifier.padding(top = 8.dp)) }
            var editNick by remember(current) { mutableStateOf(current.nickname.orEmpty()) }
            var editSig by remember(current) { mutableStateOf(current.signature.orEmpty()) }
            OutlinedTextField(editNick, { editNick = it }, label = { Text("昵称") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            OutlinedTextField(editSig, { editSig = it }, label = { Text("签名") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Button(onClick = {
                service.updateProfile(editNick, editSig).observeOnce { state ->
                    if (state.state == DataState.STATE.SUCCESS) refresh++
                    else error = state.message ?: "保存失败"
                }
            }, Modifier.padding(top = 6.dp)) { Text("保存资料") }
            error?.let { Text("错误：$it") }
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Button(onClick = { refresh++; profile = null }) { Text("刷新") }
            Button(onClick = { service.logout(); profile = null; refresh++ }, Modifier.padding(start = 8.dp)) { Text("登出") }
        }
    }
}

private fun <T> LiveData<T>.observeOnce(onChanged: (T) -> Unit) {
    val observer = object : Observer<T> {
        override fun onChanged(value: T) { removeObserver(this); onChanged(value) }
    }
    observeForever(observer)
}
