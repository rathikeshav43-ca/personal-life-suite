package com.dayroutine.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType

/** One local owner per installed app; does not create a remote identity or segregate multiple users. */
object SuiteProfile {
    fun prefs(c:Context)=c.getSharedPreferences("suite_owner_v1",Context.MODE_PRIVATE)
    fun ready(c:Context)=prefs(c).getBoolean("setup",false)
    fun name(c:Context)=prefs(c).getString("name","").orEmpty()
    fun skip(c:Context)=prefs(c).edit().putBoolean("setup",true).commit()
}
@Composable fun SuiteProfileScreen(first:Boolean,onAccount:()->Unit={},onDone:()->Unit) {
    val c=LocalContext.current;val prefs=SuiteProfile.prefs(c);val linked=SuiteAccount.bound(c)!=null
    var name by remember {mutableStateOf(SuiteProfile.name(c).ifBlank{Mods.name})}
    var age by remember {mutableStateOf(prefs.getString("age","").orEmpty())}
    var goal by remember {mutableStateOf(prefs.getString("goal","").orEmpty())}
    val hint=when { Suite.health->"Health tracking goal";Suite.finance->"Financial goal";Suite.planner->"Productivity goal";else->"Journaling intention" }
    val validAge=age.isBlank() || (age.toIntOrNull() ?: -1) in 18..120
    Column(Modifier.fillMaxSize().imePadding().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(if(first)"Make ${Suite.title} yours" else "Your profile",style=MaterialTheme.typography.headlineSmall)
            Text(if(linked)"Shared name and age are managed in Shared account. Your app-specific goal stays local." else "Use a local profile, or optionally link a verified shared account across the four apps.")
            OutlinedButton(onClick=onAccount,modifier=Modifier.fillMaxWidth()){Text(if(linked)"Manage shared account" else "Connect shared account (Google / mobile / email)") }
            if(!SuiteAccount.configured()) Text("Cloud login is not configured in this APK. You can still create a local profile.",color=MaterialTheme.colorScheme.error)
            OutlinedTextField(name,{name=it.take(80)},label={Text("Display name")},enabled=!linked,singleLine=true,modifier=Modifier.fillMaxWidth())
            if(Suite.health || Suite.finance) OutlinedTextField(age,{age=it.filter(Char::isDigit).take(3)},label={Text("Age in years (optional)")},enabled=!linked,isError=!validAge,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),supportingText={Text("18–120; not used to generate medical or investment advice.")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(goal,{goal=it.take(250)},label={Text(hint)},minLines=2,modifier=Modifier.fillMaxWidth())
        }
        Button(enabled=name.isNotBlank() && validAge,onClick={
            if(prefs.edit().apply { if(!linked) { putString("name",name.trim());putString("age",age) };putString("goal",goal.trim());putBoolean("setup",true) }.commit()) {Mods.name=SuiteProfile.name(c);onDone()} else toast(c,"Could not save profile")
        },modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Save profile")}
        OutlinedButton(onClick={if(!first || SuiteProfile.skip(c))onDone()},modifier=Modifier.fillMaxWidth().testTag("profile_skip")){Text(if(first)"Skip for now" else "Cancel")}
    }
}
