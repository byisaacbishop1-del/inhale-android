# INHALE. itself uses no reflection, serialization or networking.
# The default Android + Compose consumer rules cover almost everything.

# lifecycle-runtime-compose 2.8.2 finds Compose UI 1.6's LocalLifecycleOwner by reflection.
# The app passes the owner in explicitly, but keep the getter so any library lookup still works
# in a shrunk release build.
-keep class androidx.compose.ui.platform.AndroidCompositionLocals_androidKt {
    *** getLocalLifecycleOwner();
}
