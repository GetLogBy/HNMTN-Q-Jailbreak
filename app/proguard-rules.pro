# 研究工具不开启混淆；这里保留 Shizuku UserService 与 AIDL 的入口，便于以后开启 R8。
-keep class com.getlogby.hnmtnq.HnmtnUserService { *; }
-keep class com.getlogby.hnmtnq.IHnmtnService { *; }
-keep class com.getlogby.hnmtnq.IHnmtnService$Stub { *; }
-keep class rikka.shizuku.** { *; }
