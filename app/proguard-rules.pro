# BookMyTurf keeps no payment credentials in the client. Add gateway-specific rules here.
# Persisted local models must retain their serialization names across optimized builds.
-keep class com.bookmyturf.app.data.** implements java.io.Serializable { *; }

# Google sign-in finds this provider by name at run time.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
