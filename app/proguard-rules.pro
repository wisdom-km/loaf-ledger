# OkHttp and Okio use reflection and optional platform classes.
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# org.json is called by name from the label reader.
-keep class org.json.** { *; }

# DataStore and the two receivers are started by the system.
-keep class androidx.datastore.** { *; }
-keep class io.github.wisdomkm.loafledger.adapters.ReminderReceiver { *; }
-keep class io.github.wisdomkm.loafledger.adapters.BootReceiver { *; }
-keep class io.github.wisdomkm.loafledger.adapters.AlarmRingService { *; }
-keep class io.github.wisdomkm.loafledger.ui.AlarmActivity { *; }
-keep class io.github.wisdomkm.loafledger.LoafApp { *; }
