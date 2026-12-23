# Rules for R8, on top of proguard-android-optimize.txt and the ones that the libraries bring along (Compose, Media3,
# DataStore, coroutines, kotlinx-serialization). Nothing in Offstream is looked up by its class name, so it needs no -keep.

# R8 already keeps what crash reports need, and puts the id of the build's mapping.txt into every line of them (r8-map-id-…).
# A -renamesourcefileattribute rule would erase that id.

# Debug messages name songs and files, so release builds don't write them. Warnings and errors stay.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
