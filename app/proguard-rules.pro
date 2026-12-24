# Retrofit, OkHttp and kotlinx.serialization ship their own rules.
# Credential Manager loads its Play Services provider by name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
