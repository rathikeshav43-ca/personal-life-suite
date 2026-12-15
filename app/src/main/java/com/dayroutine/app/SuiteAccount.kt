package com.dayroutine.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.FirebaseException
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Only identity and the explicitly shared profile use Firebase. No record store is passed to this object. */
object SuiteAccount {
    private const val APP = "pls-identity"
    private const val COLLECTION = "plsProfiles"
    private fun prefs(c: Context) = c.getSharedPreferences("suite_account_binding_v1", Context.MODE_PRIVATE)
    fun bound(c: Context): String? = prefs(c).getString("uid", null)
    fun configured() = !Suite.legacy && BuildConfig.SUITE_FB_PROJECT.isNotBlank() && BuildConfig.SUITE_FB_API_KEY.isNotBlank() && BuildConfig.SUITE_FB_APP_ID.isNotBlank()
    @Synchronized private fun app(c: Context): FirebaseApp {
        check(configured()) { "Firebase client configuration missing" }
        return FirebaseApp.getApps(c).firstOrNull { it.name == APP } ?: requireNotNull(FirebaseApp.initializeApp(c.applicationContext, FirebaseOptions.Builder()
            .setProjectId(BuildConfig.SUITE_FB_PROJECT).setApiKey(BuildConfig.SUITE_FB_API_KEY).setApplicationId(BuildConfig.SUITE_FB_APP_ID).build(), APP))
    }
    fun auth(c: Context): FirebaseAuth = FirebaseAuth.getInstance(app(c))
    fun user(c: Context): FirebaseUser? = if (configured()) runCatching { auth(c).currentUser }.getOrNull() else null
    fun verifiedIdentity(u:FirebaseUser?):Boolean = u != null && (u.isEmailVerified || !u.phoneNumber.isNullOrBlank())
    fun googleConfigured() = configured() && BuildConfig.SUITE_GOOGLE_WEB_CLIENT_ID.isNotBlank()
    suspend fun googleCredential(act:MainActivity):AuthCredential {
        check(googleConfigured()) { "Google provider configuration missing. Enable Google and download fresh Firebase config." }
        val option=GetSignInWithGoogleOption.Builder(BuildConfig.SUITE_GOOGLE_WEB_CLIENT_ID).build()
        val request=GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential=CredentialManager.create(act).getCredential(act,request).credential
        check(credential is CustomCredential && credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "No Google identity received" }
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken,null)
    }
    fun signInCredential(c:Context,credential:AuthCredential,link:Boolean=false) {
        check(bound(c)==null || AccountPolicy.sameProject(prefs(c).getString("project",null),BuildConfig.SUITE_FB_PROJECT)) { "This installation belongs to a different Firebase project" }
        val a=auth(c)
        if(link) {
            val u=verified(c)
            u.linkWithCredential(credential).waitFor()
        } else a.signInWithCredential(credential).waitFor()
        val u=a.currentUser ?: error("Sign-in failed")
        if(bound(c)!=null && bound(c)!=u.uid) { a.signOut();error("Different account. Use the original owner account or a sign-in method linked to it.") }
    }
    fun mayOpen(c: Context): Boolean {
        val owner=bound(c) ?: return true
        if(!AccountPolicy.sameProject(prefs(c).getString("project",null),BuildConfig.SUITE_FB_PROJECT))return false
        val u=user(c)
        return AccountPolicy.mayOpen(owner,u?.uid,verifiedIdentity(u))
    }
    private var database: FirebaseFirestore? = null
    @Synchronized private fun db(c: Context): FirebaseFirestore = database ?: FirebaseFirestore.getInstance(app(c)).also {
        it.firestoreSettings = FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
        database=it
    }
    private fun <T> Task<T>.waitFor(): T = Tasks.await(this, 25, TimeUnit.SECONDS)
    data class Profile(val name:String,val age:String)
    private fun verified(c:Context): FirebaseUser {
        check(bound(c)==null || AccountPolicy.sameProject(prefs(c).getString("project",null),BuildConfig.SUITE_FB_PROJECT)) { "This installation belongs to a different Firebase project" }
        val u=auth(c).currentUser ?: error("Sign in first")
        u.reload().waitFor()
        check(verifiedIdentity(u)) { "Verify your email or phone, then tap Continue" }
        u.getIdToken(true).waitFor()
        check(AccountPolicy.mayBind(bound(c),u.uid,true)) { "This installation belongs to a different account" }
        return u
    }
    private fun read(c: Context,u: FirebaseUser): Profile? {
        val doc=db(c).collection(COLLECTION).document(u.uid).get(Source.SERVER).waitFor()
        if(!doc.exists())return null
        val p=Profile(doc.getString("displayName").orEmpty(),doc.getString("age").orEmpty())
        check(AccountPolicy.validProfile(p.name,p.age)){"Invalid cloud profile; contact the project owner"}
        return p
    }
    fun signIn(c:Context,email:String,password:String,create:Boolean) {
        check(bound(c)==null || AccountPolicy.sameProject(prefs(c).getString("project",null),BuildConfig.SUITE_FB_PROJECT)) { "This installation belongs to a different Firebase project" }
        val a=auth(c)
        if(create) {
            check(bound(c)==null){"This installation already belongs to an account"}
            a.createUserWithEmailAndPassword(email.trim(),password).waitFor()
            a.currentUser?.sendEmailVerification()?.waitFor()
        } else a.signInWithEmailAndPassword(email.trim(),password).waitFor()
        val u=a.currentUser ?: error("Sign-in failed")
        if(bound(c)!=null && bound(c)!=u.uid) { a.signOut();error("Different account. Sign in with the original owner account.") }
    }
    fun resend(c:Context) { (auth(c).currentUser ?: error("Sign in first")).sendEmailVerification().waitFor() }
    fun reset(c:Context,email:String) { auth(c).sendPasswordResetEmail(email.trim()).waitFor() }
    fun signOut(c:Context) { if(configured())auth(c).signOut(); Lock.unlocked.value=false }
    fun fetch(c:Context):Profile?=read(c,verified(c))
    fun refreshBound(c:Context): Boolean {
        if(bound(c)==null || !mayOpen(c)) return false
        val u=verified(c)
        val p=read(c,u) ?: return false
        if(auth(c).currentUser?.uid!=u.uid) return false
        cacheAndBind(c,u,p)
        return true
    }
    // Only on explicit profile confirmation. Never writes entries, medical data, goals or financial data.
    fun saveAndBind(c:Context,p:Profile,allowUpdate:Boolean) {
        check(AccountPolicy.validProfile(p.name,p.age)){"Enter a name and optional adult age"}
        val u=verified(c)
        val ref=db(c).collection(COLLECTION).document(u.uid)
        // Transaction protects a profile created in another app between preview and confirmation.
        val saved=db(c).runTransaction { tx ->
            val doc=tx.get(ref)
            if(doc.exists() && !allowUpdate) {
                Profile(doc.getString("displayName").orEmpty(),doc.getString("age").orEmpty())
            } else {
                tx.set(ref,mapOf("displayName" to p.name.trim(),"age" to p.age,"schema" to 1L))
                Profile(p.name.trim(),p.age)
            }
        }.waitFor()
        cacheAndBind(c,u,saved)
    }
    fun useExisting(c:Context) { val u=verified(c);cacheAndBind(c,u,read(c,u) ?: error("Create your shared profile first")) }
    private fun cacheAndBind(c:Context,u:FirebaseUser,p:Profile) {
        check(auth(c).currentUser?.uid==u.uid && AccountPolicy.mayBind(bound(c),u.uid,verifiedIdentity(u)) && AccountPolicy.validProfile(p.name,p.age))
        // Commit UID first: a failed cache write must not leave records open to another account.
        check(prefs(c).edit().putString("uid",u.uid).putString("project",BuildConfig.SUITE_FB_PROJECT).commit()){ "Could not bind local records" }
        check(SuiteProfile.prefs(c).edit().putString("name",p.name).putString("age",p.age).putBoolean("setup",true).commit()){ "Could not cache profile" }
    }
}

@Composable fun SuiteAccountScreen(act:MainActivity, required:Boolean, onDone:()->Unit) {
    val scope=rememberCoroutineScope()
    var email by remember { mutableStateOf(SuiteAccount.user(act)?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var user by remember { mutableStateOf(SuiteAccount.user(act)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var fetched by remember { mutableStateOf(false) }
    var existing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(if(required) "" else SuiteProfile.name(act)) }
    var age by remember { mutableStateOf(if(required) "" else SuiteProfile.prefs(act).getString("age","").orEmpty()) }
    var approved by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("+91") }
    var code by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var phoneActive by remember { mutableStateOf(false) }
    var phoneLink by remember { mutableStateOf(false) }
    var phoneConsent by remember { mutableStateOf(false) }
    var phoneGeneration by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { phoneGeneration++ } }
    val bound=SuiteAccount.bound(act)
    BackHandler(enabled=busy) { /* Finish the current account operation before navigating away. */ }
    fun work(block:()->Unit, success:()->Unit={}) {
        busy=true;message=""
        scope.launch {
            val result=withContext(Dispatchers.IO){runCatching { block() }}
            busy=false;user=SuiteAccount.user(act);password=""
            result.onSuccess{success()}.onFailure{message=it.message?.take(180) ?: "Account operation failed"}
        }
    }
    fun loadProfile() { var p:SuiteAccount.Profile?=null;work({p=SuiteAccount.fetch(act)},{existing=p!=null;p?.let{name=it.name;age=it.age};if(p==null && name.isBlank())name=user?.displayName.orEmpty().take(80);fetched=true}) }
    fun google(link:Boolean) {
        busy=true;message="";scope.launch {
            val result=runCatching {
                val credential=SuiteAccount.googleCredential(act)
                withContext(Dispatchers.IO) { SuiteAccount.signInCredential(act,credential,link) }
            }
            busy=false;user=SuiteAccount.user(act);fetched=false;approved=false
            result.onSuccess { loadProfile() }.onFailure { message=it.message?.take(180) ?: "Google sign-in failed" }
        }
    }
    fun completePhone(credential:PhoneAuthCredential) {
        val link=phoneLink;phoneGeneration++;phoneActive=false;verificationId=null;code="";phoneConsent=false
        work({SuiteAccount.signInCredential(act,credential,link)},{fetched=false;approved=false;loadProfile()})
    }
    fun sendPhone(link:Boolean) {
        phoneActive=true;phoneLink=link;busy=true;message="";verificationId=null;code="";val generation=++phoneGeneration
        val callbacks=object:PhoneAuthProvider.OnVerificationStateChangedCallbacks(){
            override fun onVerificationCompleted(credential:PhoneAuthCredential) { if(generation==phoneGeneration && phoneActive)completePhone(credential) }
            override fun onVerificationFailed(e:FirebaseException) { if(generation==phoneGeneration){busy=false;phoneActive=false;message=e.message?.take(180) ?: "SMS verification failed"} }
            override fun onCodeSent(id:String,token:PhoneAuthProvider.ForceResendingToken){if(generation==phoneGeneration){verificationId=id;busy=false;message="Enter the SMS verification code."}}
            override fun onCodeAutoRetrievalTimeOut(id:String){if(generation==phoneGeneration){verificationId=id;busy=false}}
        }
        runCatching { PhoneAuthProvider.verifyPhoneNumber(PhoneAuthOptions.newBuilder(SuiteAccount.auth(act)).setPhoneNumber(phone.trim()).setTimeout(60L,TimeUnit.SECONDS).setActivity(act).setCallbacks(callbacks).build()) }
            .onFailure { busy=false;phoneActive=false;message=it.message?.take(180) ?: "SMS request failed" }
    }
    val phoneValid=phone.matches(Regex("\\+[1-9][0-9]{7,14}"))
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Shared account",style=MaterialTheme.typography.headlineSmall)
        Text("Use one shared account across the four apps: Google, verified email or mobile OTP. Only sign-in and shared display name / optional adult age go online. Records and app-specific goals remain on this device.")
        Text("One owner per installed app. Linking assigns all existing local records to that owner. Do not link another person's account. For different family members, use separate Android user profiles or devices. Signing out pauses private planner/journal reminders; generic medicine reminders can continue.")
        if(!SuiteAccount.configured()) Text("Firebase is not configured in this build. Ask the project owner to install a configured build.",color=MaterialTheme.colorScheme.error)
        else if(phoneActive) {
            Text("Mobile verification",style=MaterialTheme.typography.titleMedium)
            Text(phone)
            if(verificationId!=null) {
                OutlinedTextField(code,{code=it.filter(Char::isDigit).take(6)},label={Text("SMS code")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                Button(enabled=!busy&&code.length==6,onClick={verificationId?.let{completePhone(PhoneAuthProvider.getCredential(it,code))}},modifier=Modifier.fillMaxWidth()){Text("Verify code")}
            }
            OutlinedButton(onClick={phoneGeneration++;phoneActive=false;busy=false;verificationId=null;code=""},modifier=Modifier.fillMaxWidth()){Text("Cancel mobile sign-in")}
        } else if(user==null) {
            Button(enabled=!busy&&SuiteAccount.googleConfigured(),onClick={google(false)},modifier=Modifier.fillMaxWidth()){Text("Continue with Google")}
            if(!SuiteAccount.googleConfigured()) Text("Google sign-in needs updated Firebase OAuth configuration.")
            HorizontalDivider()
            OutlinedTextField(phone,{phone=it.take(16)},label={Text("Mobile number (+country code)")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
            Row {Checkbox(phoneConsent,{phoneConsent=it},enabled=!busy);Text("I agree to Google processing my phone number for verification and abuse prevention. SMS charges may apply.")}
            OutlinedButton(enabled=!busy&&phoneValid&&phoneConsent,onClick={sendPhone(false)},modifier=Modifier.fillMaxWidth()){Text("Send OTP")}
            HorizontalDivider()

            OutlinedTextField(email,{email=it.take(254)},label={Text("Email")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=!busy)
            OutlinedTextField(password,{password=it},label={Text("Password")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),enabled=!busy)
            Button(enabled=!busy&&email.contains('@')&&password.isNotBlank(),onClick={val e=email;val pw=password;work({SuiteAccount.signIn(act,e,pw,false)},{message="Signed in. Continue to verify and load your profile."})},modifier=Modifier.fillMaxWidth()){Text("Sign in")}
            if(bound==null) OutlinedButton(enabled=!busy&&email.contains('@')&&password.length>=8,onClick={val e=email;val pw=password;work({SuiteAccount.signIn(act,e,pw,true)},{message="Check your email for verification."})},modifier=Modifier.fillMaxWidth()){Text("Create account")}
            TextButton(enabled=!busy&&email.contains('@'),onClick={val e=email;work({SuiteAccount.reset(act,e)},{message="If an account exists, check your email."})}){Text("Reset password")}
        } else {
            Text(user?.email ?: user?.phoneNumber.orEmpty())
            Button(enabled=!busy,onClick={loadProfile()},modifier=Modifier.fillMaxWidth()){Text("Continue / load shared profile")}
            if(!SuiteAccount.verifiedIdentity(user) && !user?.email.isNullOrBlank()) TextButton(enabled=!busy,onClick={work({SuiteAccount.resend(act)},{message="Verification email requested"})}){Text("Resend verification email")}
            if(fetched) {
                OutlinedTextField(name,{name=it.take(80)},label={Text("Shared display name")},singleLine=true,enabled=!busy&&(!existing||bound!=null),modifier=Modifier.fillMaxWidth())
                OutlinedTextField(age,{age=it.filter(Char::isDigit).take(3)},label={Text("Shared adult age (optional)")},enabled=!busy&&(!existing||bound!=null),modifier=Modifier.fillMaxWidth())
                if(bound==null) Row {Checkbox(approved,{approved=it},enabled=!busy);Text("I confirm these existing local records belong to this account and agree to share only this profile across apps.")}
                Button(enabled=!busy&&(bound!=null||approved)&&AccountPolicy.validProfile(name,age),onClick={val p=SuiteAccount.Profile(name,age);work({if(existing&&bound==null)SuiteAccount.useExisting(act) else SuiteAccount.saveAndBind(act,p,bound!=null)},{Mods.name=SuiteProfile.name(act);Widgets.refresh(act);onDone()})},modifier=Modifier.fillMaxWidth()){Text(if(bound==null)"Link this installation" else "Save shared profile")}
            }
            if(bound!=null && SuiteAccount.verifiedIdentity(user)) {
                HorizontalDivider();Text("Link another sign-in method to this same account")
                if(user?.providerData?.none{it.providerId=="google.com"}==true) OutlinedButton(enabled=!busy&&SuiteAccount.googleConfigured(),onClick={google(true)},modifier=Modifier.fillMaxWidth()){Text("Link Google account")}
                if(user?.phoneNumber.isNullOrBlank()) {
                    OutlinedTextField(phone,{phone=it.take(16)},label={Text("Mobile number (+country code)")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                    Row {Checkbox(phoneConsent,{phoneConsent=it},enabled=!busy);Text("I agree to Google processing my number for verification and abuse prevention.")}
                    OutlinedButton(enabled=!busy&&phoneValid&&phoneConsent,onClick={sendPhone(true)},modifier=Modifier.fillMaxWidth()){Text("Link mobile number")}
                }
            }
            OutlinedButton(enabled=!busy,onClick={SuiteAccount.signOut(act);Widgets.refresh(act);if(!Suite.health)act.getSystemService(android.app.NotificationManager::class.java)?.cancelAll();user=null;fetched=false;approved=false;message="Signed out. Local records are retained.";if(bound!=null&&!required){act.launch.value=null;act.share.value=null;onDone()}},modifier=Modifier.fillMaxWidth()){Text("Sign out")}
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank())Text(message)
        if(!required) TextButton(enabled=!busy,onClick={onDone()}){Text("Back")}
        else TextButton(enabled=!busy,onClick={act.finish()}){Text("Exit")}
    }
}
