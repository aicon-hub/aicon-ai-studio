# Keep classes with native methods, and the method names: the llama.cpp
# bindings in aicon-llama.cpp are looked up by their Java_... names, and R8
# would rename them in minified release builds without this rule.
-keepclasseswithmembernames class * {
    native <methods>;
}
