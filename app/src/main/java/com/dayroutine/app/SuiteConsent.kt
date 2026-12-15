package com.dayroutine.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

object SuiteConsent {
    const val VERSION = "2026-12-16-private-v5"
    private fun prefs(c: Context) = c.getSharedPreferences("suite_consent",Context.MODE_PRIVATE)
    fun accepted(c: Context) = prefs(c).getString("version",null)==VERSION
    fun accept(c: Context) = prefs(c).edit().putString("version",VERSION).putLong("accepted_at",System.currentTimeMillis()).commit()
    val terms = "Private adult testing only. Use your own or authorised data. You retain rights to your entries. This software is experimental; records and calculations may be inaccurate or lost. It is not medical advice, a guaranteed medication alarm, investment advice, a tax filing service or an emergency service. No professional services are enabled. Follow prescribed treatment and verify financial calculations independently. Do not infringe third-party rights. Indian law applies; mandatory statutory rights are not excluded."
    val data get() = when { Suite.health -> "Medicine schedules, stock, doses, hydration, symptoms, sleep, appointment notes, optional medical PDF/image attachments, readings, fitness and nutrition records to track your health. Local reminder notifications are optional and approximate. Opening a medical attachment shares it with the viewer you select. You may manually share a selected dose or measurement after confirmation; no automatic caregiver monitoring is enabled."; Suite.journal -> "Journal text, mood, attachments, voice recordings and an optional planner summary to create personal entries."; Suite.planner -> "Routine, activity times, habits, calendar and optional contacts to plan and track time. Tasks, deadlines and optional profile details stay on this device. A summary is sent to the journal or selected schedule text shared with another app only after your confirmation. Shared copies are outside our control."; else -> "Financial entries, employer reimbursement claims and linked receipts, people and companies, accounts, assets, liabilities, manual asset valuations, insurance coverage targets and investment records for personal tracking and reports. Optional CSV and JSON snapshot exports are unencrypted; choose a private destination." }
    val privacy get() = "$data Optional local display name, adult age where applicable, and personal goal are used for profile display and local preferences, not automated advice. Records are intended to remain in app-private device storage in this split build. They are not guaranteed to be separately encrypted. Optional shared account: Firebase Authentication processes your email, Google account identity or verified mobile number, authentication credentials/tokens and service metadata. Phone numbers provided for SMS sign-in are processed and stored by Google for verification and abuse prevention; SMS charges may apply; Firestore stores your shared display name and optional adult age under your account UID. A local copy supports offline use. Passwords are not stored in Firestore. App-specific goals, journal, health, finance and planner records are not uploaded by the account feature. Existing Firebase authentication services may process data outside India; review provider terms. No cloud record backup, ads, analytics or professional data sharing is intended in this preview. Signing out retains local records and the owner binding; it is not account deletion. Contact the private project owner to request cloud profile/account deletion. Optional permissions are subject to Android controls; sharing/export may create separate copies. Keep only test data until the security and backup review is complete. To stop local processing, stop using the app and revoke permissions in Android Settings. To erase local records and acceptance, use Android Settings > Apps > this app > Storage > Clear data; this is irreversible and does not erase exported copies. Support: +91 9370979499. The operator is the private repository owner; formal publisher and grievance details must be added before external distribution."
}

@Composable fun ConsentGate(act: MainActivity, onAccept: () -> Unit) {
    var terms by remember { mutableStateOf(false) }; var privacy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(Suite.title,style=MaterialTheme.typography.headlineMedium)
        Text("Private development preview",style=MaterialTheme.typography.titleMedium)
        Text("Terms of use",style=MaterialTheme.typography.titleLarge); Text(SuiteConsent.terms)
        Row(verticalAlignment=Alignment.CenterVertically) {Checkbox(checked=terms,onCheckedChange={terms=it});Text("I accept the terms of use")}
        HorizontalDivider(); Text("Separate privacy notice",style=MaterialTheme.typography.titleLarge);Text(SuiteConsent.privacy)
        Row(verticalAlignment=Alignment.CenterVertically) {Checkbox(checked=privacy,onCheckedChange={privacy=it});Text("I consent to the described processing")}
        Button(enabled=terms&&privacy,onClick={if(SuiteConsent.accept(act)) onAccept() else toast(act,"Could not record acceptance")},modifier=Modifier.fillMaxWidth()){Text("Accept and continue")}
        OutlinedButton(onClick={act.finish()},modifier=Modifier.fillMaxWidth()){Text("Decline and exit")}
        Text("Notice version ${SuiteConsent.VERSION}")
    }
}
