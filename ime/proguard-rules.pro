# R8 rules for Swoop. The IME service is referenced from the manifest (kept automatically by AGP's generated rules).
# Add rules here only with a comment saying which crash or missing class made them necessary.

# R66 (owner: "sometimes, but rarely, the keyboard app crashes"): the crash record in Diagnostics (CrashLog) must name the place in the code. The source is public: hiding names buys nothing.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
