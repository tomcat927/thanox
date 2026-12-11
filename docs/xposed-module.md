# Thanox 涓汉鐗?路 Xposed / LSPosed 妯″潡鏂规

## 鑳屾櫙
绾?Shizuku/root锛坅ppops/am/pm锛夋棤娉曞疄鐜拌嚜鍚嫤鎴€佸悗鍙?鍞ら啋閿佹嫤鎴€佹潈闄愭彁閱掋€侀€氱煡浜睆銆侀殣鍖?搴旂敤閿佺瓑鈥斺€旇繖浜涢兘闇€瑕?**Xposed hook**銆?鏈満锛堢孩绫?Note 12 Turbo锛宍bd6e7d6b`锛夊凡瑁?**Magisk(alpha) + Zygisk + Zygisk-LSPosed**锛屽叿澶囧姞杞?Xposed 妯″潡鐨勮兘鍔涖€?
## 瀹樻柟 Thanox 濡備綍瀹炵幇锛堝凡鏍稿疄锛孉PK 瀹炴祴 + 婧愮爜锛?- 璁稿彲锛?*Apache-2.0**锛堝彲鍙傝€?澶嶇敤锛岄渶缃插悕锛?- 缂栬瘧渚濊禆锛?*缁忓吀 Xposed API 82**锛堝畼鏂逛粨搴撹嚜甯?`android/android_sdk/xposed-api-82.jar`锛?- 鑷缓鎶借薄灞?`patchx-lib`锛?  - `IXposedHook`锛堥挬瀛愭帴鍙ｏ級
  - `ISystemServerLoaded`锛坰ystem_server 鍔犺浇瀹屾垚鏃舵敞鍐岄挬瀛愶級
  - `IPackageLoaded`锛堟寜鐩爣鍖呮敞鍏ユ椂娉ㄥ唽閽╁瓙锛?  - `XposedRuntime` / `XposedAdapter` / `Hooks.kt` / `XposedLogger`
  - 娉ㄨВ澶勭悊鍣?`@XposedHook`锛坄xposed_hook_annotation` + `xposed_hook_compiler`锛夎嚜鍔ㄧ敓鎴愰挬瀛愭敞鍐岃〃
- 瑁呮満 Pro 鐗堟墦鍖呬负**鏂扮増 LibXposed 妯″潡**锛歚META-INF/xposed/{module.prop,java_init.list,scope.list}`
  - `module.prop`: `minApiVersion=53 targetApiVersion=100 staticScope=false`
  - `java_init.list`: `...services.xposed.LSPosedHookEntry`
  - `scope.list`: `system`锛堟敞鍏?system_server锛?
## 鎴戜滑鐨勮惤鍦版柟妗堬紙褰撳墠杩涘害锛?1. 閲囩敤涓庡畼鏂瑰悓婧愮殑 **xposed-api-82.jar**锛堝凡 vendor 鍒?`app/libs/xposed-api-82.jar`锛宍compileOnly(files(...))`锛?2. AndroidManifest 澹版槑缁忓吀妯″潡鍏冩暟鎹細
   - `xposedmodule=true` / `xposeddescription` / `xposedminversion=82` / `xposedscope=@array/xposed_scope`
3. `app/src/main/assets/xposed_init` 鈫?`com.tomcat927.thanox.pro.xposed.HookEntry`
4. `HookEntry`锛坄IXposedHookLoadPackage`锛夊厛鍙墦鏃ュ織楠岃瘉鍔犺浇锛涘悗缁寜銆孖SystemServerLoaded / IPackageLoaded銆嶆媶鍒嗗悇鍔熻兘
5. 榛樿浣滅敤鍩?`xposed_scope` 浠?`com.tomcat927.thanox.pro`锛堝畨鍏ㄩ獙璇侊紝涓嶅姩绯荤粺妗嗘灦锛?
### 楠岃瘉锛歀SPosed 宸茶瘑鍒ā鍧?鏌ヨ `/data/adb/lspd/config/modules_config.db` 鐨?`modules` 琛細
```
com.tomcat927.thanox.pro | enabled=0   鈫?琚瘑鍒紝寰呭惎鐢?github.tornaco.android.thanos.pro | enabled=1  鈫?瀹樻柟 Thanox
```
璇存槑 APK 鏄湁鏁?LSPosed 妯″潡銆?
## 鍚敤姝ラ锛堣澶囩锛岀敤鎴锋搷浣滐級
1. 鎵撳紑 LSPosed 绠＄悊鍣?鈫?妯″潡 鈫?鍕鹃€夈€孴hanox銆?com.tomcat927.thanox.pro)
2. 浣滅敤鍩燂細鍏堝彧鍕俱€孴hanox銆嶈嚜韬獙璇佸姞杞斤紱瑕佸仛绯荤粺绾ф嫤鎴啀鍕俱€岀郴缁熸鏋?android)銆?3. 閲嶅惎鎵嬫満
4. 楠岃瘉锛歚adb logcat -d | grep -i '\[Thanox\]'` 鎴栫湅 `/data/adb/lspd/log/modules_*.log`

## 鍚庣画璺嚎锛堥€愬姛鑳界Щ妞嶏紝鍙傝€冨畼鏂?patchx 缁撴瀯锛?- 鑷惎鎷︽埅锛歨ook `ActivityThread` / `Instrumentation` 鎴?`ActivityManagerService` 鐨勫惎鍔ㄨ矾寰勶紙system_server 渚э級
- 鍚庡彴杩愯闄愬埗 / 鍞ら啋閿?/ JobScheduler / Service 鍚嶇骇鎷︽埅锛歴ystem_server 渚?hook
- 鏉冮檺璁块棶鎻愰啋锛堝壀璐存澘/浼犳劅鍣?鍖呮煡璇級锛歴ystem_server `AppOps`/鏉冮檺鍥炶皟
- 閫氱煡浜睆锛歚NotificationManagerService` hook
- 闅愬尶/搴旂敤閿侊細`PackageManager` / Activity 鍚姩鎷︽埅
- 姣忔潯 hook 蹇呴』绐勪綔鐢ㄥ煙銆佸彲寮€鍏炽€佸け璐ヤ笉宕╃洰鏍囪繘绋嬶紙try/catch + 杩滅▼閰嶇疆锛?
> 娉ㄦ剰锛歨ook 鍐欓敊浼氬鑷寸洰鏍囧簲鐢?绯荤粺杩涚▼宕╂簝銆傚姟蹇呭皬姝ャ€佸彲鍥炴粴銆佺湡鏈洪獙璇併€?
## 楠岃瘉缁撴灉锛堟垚鍔燂級
- 鍦?modules_config.db 灏嗘湰妯″潡 enabled=1銆乻cope=com.tomcat927.thanox.pro锛岄噸鍚悗 LSPosed 娉ㄥ叆鎴愬姛銆?- LSPosed 鏃ュ織锛歀oading legacy module com.tomcat927.thanox.pro 鈫?Loading class ...xposed.HookEntry 鈫?[Thanox] hook loaded in com.tomcat927.thanox.pro (pid=11995)銆?- 缁撹锛歑posed 妯″潡楠ㄦ灦绔埌绔彲鐢紙璇嗗埆鈫掑惎鐢ㄢ啋娉ㄥ叆鈫扝ookEntry 鎵ц锛夈€?- 涓嬩竴姝ワ細鎶?scope 澧炲姞 system锛堟敞鍏?system_server锛変互鎵胯浇鑷惎/鍚庡彴/鍞ら啋閿佺瓑绯荤粺绾?hook锛涢€愬姛鑳藉疄鐜般€?

## 绗竴涓湡瀹?hook 宸茶窇閫氾細閫氱煡浜睆锛?026-12-11锛?- 浣滅敤鍩熸柊澧?`system`锛堟敞鍏?system_server锛夛紝寮€鏈虹ǔ瀹氭棤 bootloop锛歚[Thanox] hook loaded in android (pid=...)`
- 瀹炵幇锛歨ook `com.android.server.notification.NotificationManagerService` 鐨?`enqueueNotificationInternal/enqueueNotification`锛圓ndroid 13/SDK33锛夛紝afterHooks 鏃惰嫢 `PowerManager.isInteractive()==false` 鍒?`wakeUp()`锛堝弽灏勮皟鐢紝鍏?try/catch 闃插穿锛?- 鐪熸満楠岃瘉锛堢孩绫?bd6e7d6b锛夛細`mWakefulness=Asleep` 鈫?`cmd notification post` 鈫?`mWakefulness=Awake`锛汱SPosed 鏃ュ織 `[Thanox] notif -> wake screen`
- 褰撳墠涓哄叏灞€鐢熸晥锛堜换浣曢€氱煡銆佸睆鐏嵆浜級锛涘悗缁寜 App/寮€鍏崇簿缁嗗寲

## 鑷惎鎷︽埅路绗竴姝ワ紙瑙傛祴锛夊畬鎴愶紙2026-12-11锛?- Hook `com.android.server.am.ProcessList.startProcessLocked`锛圓ndroid13 閲嶈浇绛惧悕锛歚String(processName), ApplicationInfo, Boolean, Integer, HostingRecord, Integer, ...`锛?- 浠?`ApplicationInfo.packageName` 鍙栧寘鍚嶏紝浠?`HostingRecord.getType()` 鍙栧惎鍔ㄦ潵婧?- 瀹炴満楠岃瘉锛氭纭緭鍑?`type=broadcast/service/content provider/activity`锛屼緥濡?  `proc-start: com.android.deskclock type=broadcast`銆乣...com.android.inputmethod.latin type=service`
- 绾?after-hook 鍙鏃ュ織锛堝墠 100 鏉￠檺娴侊級锛岄浂琛屼负鏀瑰彉銆侀浂宕╂簝
- 涓嬩竴姝ワ紙绗簩姝ヂ锋嫤鎴級锛氬懡涓€屽寘鍦ㄩ粦鍚嶅崟 涓?type鈭坽broadcast,service,content provider}銆嶁啋 beforeHook `setResult(null)` 闃绘柇杩涚▼鍚姩锛涢粦鍚嶅崟鏉ヨ嚜鏂囦欢锛堥粯璁ょ┖=瀹屽叏鎯版€э紝瀹夊叏锛夛紱鍐嶇湡鏈洪獙璇佹煇 App 琚樆姝㈣嚜鍚?

## 鑷惎鎷︽埅路绗簩姝ワ紙鐪熸嫤鎴級瀹屾垚锛?026-12-11锛?- 鏍瑰洜锛歴ystem_server(uid1000) 鍥?SELinux 璇讳笉鍒?`/data/local/tmp` 鈫?榛戝悕鍗曢潤榛樹负绌恒€傛敼璇?`/data/system/thanox/autostart_block` 瑙ｅ喅銆?- 鎷︽埅閫昏緫锛歚ProcessList.startProcessLocked` beforeHook锛宍dataOf()` 鍏煎涓ょ閲嶈浇锛圓pplicationInfo / ProcessRecord.info.packageName锛夊彇鍖呭悕锛宍HostingRecord.getType()` 鍙栨潵婧愶紱鍛戒腑銆岄粦鍚嶅崟 + broadcast/service/content provider銆嶁啋 `setResult(null)`銆?- 鐪熸満楠岃瘉锛堢孩绫?bd6e7d6b锛夛細`am force-stop` 鏈簲鐢?+ root 鍙?`BOOT_COMPLETED -f 0x20` 鈫?杩涚▼鏈鎷夎捣锛坧id 绌猴級+ 鏃ュ織 `[Thanox] blocked autostart: com.tomcat927.thanox.pro type=broadcast setResult=true`銆?- 娓呯┖榛戝悕鍗曞悗 App 姝ｅ父鍚姩锛坧id 瀛樺湪锛夛紝纭榛樿鎯版€с€佸畨鍏ㄣ€?

## 閫氱煡浜睆 鍙帶寮€鍏筹紙2026-12-11锛?- hook 璇?`/data/system/thanox/notif_wake`锛堥粯璁ゅ紑锛夛紱Home銆岄€氱煡涓績鈫掗€氱煡浜睆銆嶇璐村脊绐楀紑鍏筹紝缁?root 鍐欏叆璇ユ枃浠躲€?- 闂ㄦ帶鐪熸満楠岃瘉锛歚notif_wake=0` 灞忕伃鍙戦€氱煡浠?Asleep锛堜笉浜級锛沗notif_wake=1` 灞忕伃鍙戦€氱煡 Asleep鈫扐wake锛堢偣浜級銆?

## 搴旂敤閿侊紙绂佹鎵撳紑锛塰ook 瀹屾垚锛?026-12-11锛?- 澶嶇敤 ProcessList.startProcessLocked锛氬悕鍗?`/data/system/thanox/applock_block` 鍐呭簲鐢?*浠讳綍鏉ユ簮锛堝惈 top-activity 鍐峰惎鍔級**鍧?setResult(null) 闃绘柇銆?- App锛氶椤点€岄殣绉佲啋搴旂敤閿併€嶇璐?鈫?AppToggleScreen(applock) 寮€鍏冲垪琛紝缁?root 閲嶅啓璇ユ枃浠躲€?- 鐪熸満楠岃瘉锛氶攣浣忔湰搴旂敤 + force-stop + `am start` 鈫?pid 绌恒€佹棩蹇?`blocked applock: com.tomcat927.thanox.pro type=top-activity setResult=true`锛涙竻绌哄悗姝ｅ父鎵撳紑锛坧id 瀛樺湪锛夈€?- UI 鍐欐枃浠堕獙璇侊細鍦ㄣ€屽簲鐢ㄩ攣銆嶉〉寮€鍚€?23浜戠洏銆嶁啋 `applock_block` = com.mfcloudcalculate.networkdisk銆?

## 鍞ら啋閿佹嫤鎴?hook 瀹屾垚锛?026-12-11锛?- hook `com.android.server.power.PowerManagerService.acquireWakeLockInternal`锛圓ndroid13锛夛紱浠庡瓧绗︿覆鍙傛暟鐢ㄢ€渓owercase 鐐瑰垎鍖呭悕鈥濇鍒欏彇鐪熷疄鍖呭悕锛涘悕鍗?`/data/system/thanox/wakelock_block` 鍐?鈫?`setResult(null)` 璺宠繃鐢宠銆?- 鐪熸満楠岃瘉锛氭妸寰俊鍔犲叆鍚嶅崟 + force-stop + 鎷夎捣 鈫?鏃ュ織澶氭潯 `[Thanox] blocked wakelock: com.tencent.mm 鈥?setResult=true`銆傛竻绌哄悗涓嶅啀鎷︽埅銆?- App锛氶椤点€屾嫇灞曗啋鍞ら啋閿佹嫤鎴€嶇璐?鈫?AppToggleScreen(wakelock) 寮€鍏冲垪琛紝缁?root 閲嶅啓璇ユ枃浠躲€?

## 鏉冮檺璁块棶鎻愰啋 hook 瀹屾垚锛?026-12-11锛?- hook `com.android.server.appop.AppOpsService` 鐨?noteOperation/noteOperationUnchecked/startOperation/startOperationImpl/checkOperation锛涗粠鍙傛暟鍙栧寘鍚?鐐瑰垎灏忓啓姝ｅ垯)涓?op code锛屾槧灏?`AppOpsManager.opToName`锛涙晱鎰?op(鐩告満/褰曢煶/瀹氫綅/閫氳褰?SMS/CALL/鍓创鏉跨瓑) 鍛戒腑鍚嶅崟鍒欒褰曘€?- 鍚嶅崟 `/data/system/thanox/perm_notify`锛堟瘡琛屽寘鍚嶏紝鎴?"*" 鍏ㄩ儴锛涢粯璁ょ┖=鎯版€э級銆?- 鐪熸満楠岃瘉锛歱erm_notify="*" 鍚庢棩蹇楀嚭鐜?`perm-use: com.google.android.gms op=COARSE_LOCATION`銆乣perm-use: com.android.providers.blockednumber op=READ_CONTACTS` 绛夈€?- App锛氶椤点€岄殣绉佲啋闅愮鎻愰啋銆嶇璐?鈫?AppToggleScreen(permnotify) 寮€鍏冲垪琛紝root 閲嶅啓璇ユ枃浠躲€?

## 鍚庡彴杩愯闄愬埗 hook 瀹屾垚锛?026-12-11锛?- 鍦?ProcStartObserver 澧炲姞 `bg_restrict` 鍚嶅崟锛坄/data/system/thanox/bg_restrict`锛夛細鍚嶅崟鍐呭簲鐢ㄧ殑鍚庡彴鏉ユ簮(service/broadcast/content provider)鍚姩涓€寰?setResult(null) 闃绘柇锛堢瓑鍚岃搴旂敤鏃犳硶鍚庡彴杩愯锛夈€?- 鐪熸満楠岃瘉锛氭湰搴旂敤鍏?bg_restrict + force-stop + root 鍙?BOOT_COMPLETED(-f 0x20) 鈫?pid 绌恒€佹棩蹇?`blocked bg-restrict: com.tomcat927.thanox.pro type=broadcast setResult=true`锛涙竻绌哄悗姝ｅ父鍚姩銆?- App锛氳缃€屽姛鑳藉叆鍙ｂ啋鍚庡彴杩愯闄愬埗銆嶁啋 AppToggleScreen(bgrestrict) 寮€鍏冲垪琛紙root 鍐欐枃浠讹級銆?

## 闅愬尶锛堥殣钘忓簲鐢級hook 瀹屾垚锛?026-12-11锛?- hook `com.android.server.pm.PackageManagerService` 涓?`com.android.server.pm.ComputerEngine`(Android13 瀹為檯瀹炵幇) 鐨?getInstalledPackages / getInstalledApplications / queryIntentActivitiesInternal锛沘fterHook 杩囨护缁撴灉涓?`/data/system/thanox/hide_apps` 鍚嶅崟鍐呯殑鍖咃紙ParceledListSlice 閲嶅缓 / List 鐩存帴杩囨护锛夈€?- 鐪熸満楠岃瘉锛歨ide_apps=com.activitymanager 鈫?`pm list packages | grep activitymanager` 涓虹┖锛堥殣钘忥級锛屾棩蹇?`hide-filter applied: getInstalledPackages/getInstalledApplications/queryIntentActivitiesInternal`锛涙竻绌哄悕鍗曞悗閲嶆柊鍑虹幇銆?- App锛氶椤点€岄殣绉佲啋闅愬尶銆嶇璐?鈫?AppToggleScreen(hideapps) 寮€鍏冲垪琛紝root 鍐欒鏂囦欢銆?

## 搴旂敤闆嗘暣缁勫姩浣滄帴鍏?Xposed锛?026-12-11锛?- AppSetsScreen 鍒嗙粍鍔ㄤ綔鏂板锛氳嚜鍚嫤鎴?鍞ら啋閿佹嫤鎴?鍚庡彴闄愬埗/闅愯棌锛屼竴閿妸鏁寸粍鎴愬憳骞傜瓑杩藉姞杩?/data/system/thanox/{autostart_block,wakelock_block,bg_restrict,hide_apps}锛坮oot锛実rep 鍘婚噸锛夈€?- 鐪熸満楠岃瘉锛歍G1(360鍎跨鍗＋+123浜戠洏) 鐐广€岄殣钘忋€嶁啋 hide_apps 鍚袱鍖呫€乣pm list` 鏌ヤ笉鍒帮紱鐐广€屽悗鍙伴檺鍒躲€嶁啋 bg_restrict 鍚袱鍖咃紱娓呯┖鍚?pm 鎭㈠鍙銆?

## 搴旂敤閿伮风湡瀹為攣灞忛〉 + 瀵嗙爜鏍￠獙锛?026-12-11锛?- 鏂板 `LockActivity`锛圕ompose锛夛細鏄剧ず銆岎煍?搴旂敤宸查攣瀹?/ 搴旂敤鍚?/ 杈撳叆瀵嗙爜 / 瑙ｉ攣銆嶏紱PIN 榛樿 1234锛圥refs.KEY_APPLOCK_PIN锛夈€?- 瀵嗙爜鏍￠獙锛氶敊璇啋鎻愮ず銆屽瘑鐮侀敊璇€嶅仠鐣欙紱姝ｇ‘鈫扵oast 瑙ｉ攣鎴愬姛 + finish銆?- 鐪熸満楠岃瘉锛堢孩绫?bd6e7d6b锛寁b65锛夛細`am start LockActivity` 鈫?杈?0000 鈫?銆屽瘑鐮侀敊璇€嶄粛鍦ㄩ攣灞忥紱鏀?1234 鈫?鐐硅В閿?鈫?LockActivity 鍏抽棴锛坱opResumedActivity=launcher锛夈€?- 寰呮帴锛氳閿?App 鎵撳紑鏃惰嚜鍔ㄥ脊鍑鸿閿佸睆椤碉紙overlay / system_server 瑙﹀彂 + 鍚庡彴寮归〉绛栫暐锛夛紝涓嬩竴姝ュ疄鐜般€?

## 搴旂敤閿?鑷姩瑙﹀彂 瀹屾垚锛?026-12-11锛?- CleanupService 姣?5s 杞鍓嶅彴(Recents.foregroundPkg)锛涘懡涓?Prefs.applockLocal 涓斾笉鍦?60s 瑙ｉ攣瀹介檺鍐?鈫?startActivity(LockActivity, NEW_TASK)銆傞渶 FGS + SYSTEM_ALERT_WINDOW(鍚庡彴寮归〉璞佸厤)銆?- LockActivity 姝ｇ‘ PIN 鍚庡啓 applock_unlock_<pkg>=now+60s锛宖inish 鎻ず鐩爣搴旂敤銆?- AppToggleScreen(applock) 鍚屾椂缁存姢 Prefs.applockLocal(鏈嶅姟鐢? 涓?/data/system/thanox/applock_block(Xposed 鍐峰惎鍔ㄦ嫤鎴敤)銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb66锛夛細閿?com.activitymanager 鈫?鎵撳紑瀹?鈫?topResumedActivity=LockActivity锛堣嚜鍔ㄥ脊鍑猴紝鏄剧ず Activity Manager锛夛紱閿?PIN 0000 鈫?瀵嗙爜閿欒鍋滅暀锛涘 PIN 1234 鈫?LockActivity 鍏抽棴銆丷esumedActivity=com.activitymanager锛泂tats 璁板綍寮€鈫掑脊閿佸睆鈫掕В閿佸け璐モ啋瑙ｉ攣鎴愬姛鈫掑叧锛涚Щ鍑哄悕鍗曞悗鎵撳紑涓嶅啀閿併€?

## 鎯呮櫙妯″紡娣卞寲锛堝鏉′欢/澶氬姩浣滐級锛?026-12-11锛?- Profile 鍗囩骇锛氭柊澧?`actions: List<String>` 澶氬姩浣滐紱瑙﹀彂鍣ㄦ柊澧?bluetooth_connected/bluetooth_disconnected锛圕leanupService 娉ㄥ唽 BluetoothDevice.ACTION_ACL_* 鎺ユ敹锛夈€?- execProfile 寰幆澶氬姩浣滐細cleanall(娓呯悊鍚庡彴)/allow_bg(鍏佽鍚庡彴)/task_clean(浠诲姟娓呯悊)/freeze(鍐荤粨)/hide(鍐?hide_apps)/clean銆?- SceneScreen 鏂板缓瀵硅瘽妗嗭細澶氳Е鍙?鐏睆/鍏呯數/钃濈墮杩?鏂?+鐩爣搴旂敤闆?鏃?鏌愰泦)+澶氬姩浣滃嬀閫夛紱鍦烘櫙鍗℃弿杩版樉绀?瑙﹀彂鈫掑姩浣滀覆鑱斻€?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb67锛夛細鏂板缓銆屽満鏅?銆嶇伃灞忊啋[娓呯悊鍚庡彴+鍏佽鍚庡彴+闅愯棌] 鐩爣 TG1 鈫?鐏睆瑙﹀彂鍚?allow_pkgs 涓?hide_apps 鍧囧啓鍏?TG1 涓ゅ簲鐢紱闅忓悗鍒犻櫎鍦烘櫙銆佹竻绌?hide_apps銆乸rofiles_json=[] 鎭㈠銆?

## 鏉冮檺绠＄悊 鍔熻兘鍖栵紙璁板綍/瑙傚療椤碉級锛?026-12-11锛?- PermNotifyHook 鍛戒腑鏁忔劅鏉冮檺(op)鏃讹紝杩藉姞璁板綍鍒?/data/system/thanox/perm_log锛堟椂闂?pkg op锛岃鏁颁笂闄愯鍓級銆?- PermissionScreen 鏀逛负鍔熻兘椤碉細璁板綍寮€鍏?鍐?perm_notify="*"锛屽苟鍒涘缓 perm_log 666) + 璇诲彇 perm_log 灞曠ず鈥滆繎鏈熸晱鎰熸潈闄愪娇鐢ㄨ褰曗€濓紝鍒锋柊銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb68锛夛細寮€鍚褰曞悗鎵撳紑鍦板浘/鐩告満 鈫?perm_log 鍑虹幇 com.google.android.apps.maps FINE_LOCATION / gms COARSE_LOCATION锛汚pp銆屾潈闄愮鐞嗐€嶉〉閫愭潯灞曠ず锛堟埅鍥撅級锛涘叧闂褰曞苟娓呯┖鏃ュ織銆?

## 搴旂敤璇︽儏 搴旂敤淇℃伅澧炲己锛堣瑙?淇℃伅瀵归綈锛夛紙2026-12-11锛?- 搴旂敤淇℃伅鍖鸿ˉ锛歎ID / 鐩爣SDK / 瀹夎鏉ユ簮(installerPackageName) / 瀹夎鏃堕棿 / 鏇存柊鏃堕棿锛堢湡 PackageManager 鏁版嵁锛夈€?- 棣栭〉杩愯鍥炬爣澧?6鈫?銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb69锛夛細360鍎跨鍗＋璇︽儏鏄剧ず 鍖呭悕/UID 10799/鐩爣 SDK 33/瀹夎鏉ユ簮 com.coolapk.market/瀹夎路鏇存柊鏃堕棿锛涙埅鍥炬牳瀵广€?

## 搴旂敤閿佽В閿佽褰?娆℃暟锛?026-12-11锛?- 搴旂敤閿侀〉椤堕儴鏂板缁熻鍗★細瑙ｉ攣鎴愬姛/鎷︽埅寮瑰嚭/瑙ｉ攣澶辫触 娆℃暟 + 鏈€杩?3 鏉″簲鐢ㄩ攣鏃ュ織锛堟簮鑷?Stats.recent 涓殑鈥滃簲鐢ㄩ攣 鈥︹€濊褰曪級銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb70锛夛細搴旂敤閿侀〉鏄剧ず鈥滆В閿佹垚鍔?2 娆?路 鎷︽埅寮瑰嚭 1 娆?路 瑙ｉ攣澶辫触 2 娆♀€? 鏈€杩戣褰曡銆?

## 璁剧疆椤?Xposed 鍔熻兘鐘舵€佹眹鎬伙紙2026-12-11锛?- 璁剧疆椤垫柊澧炪€孹posed 鍔熻兘鐘舵€併€嶅崱锛氬簲鐢ㄩ攣/鐧藉悕鍗?浠诲姟娓呯悊/鑷惎鎷︽埅/鍞ら啋閿佹嫤鎴?鍚庡彴杩愯闄愬埗/闅愬尶 璁℃暟 + 鏉冮檺璁板綍 寮€/鍏筹紙璇?Prefs + /data/system/thanox 鍚嶅崟锛夈€?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb72锛夛細璁剧疆椤垫樉绀?搴旂敤閿?/鐧藉悕鍗?/浠诲姟娓呯悊2/鑷惎0/鍞ら啋閿?/鍚庡彴闄愬埗0/闅愬尶0/鏉冮檺璁板綍鍏筹紱鎴浘鏍稿銆?

## 寰俊浠ｆ敹 闄嶇骇瀹炵幇锛?026-12-11锛?- 鏂板 NotificationListenerService WeChatCollectorService锛氱洃鍚€氱煡鍐欏叆 NotifLog(Prefs, 鐜舰200)銆傞噸鐐瑰井淇★紝鍏朵綑涔熻褰曘€?- WeChatCollectScreen锛氬睍绀恒€屽凡浠ｆ敹閫氱煡(鏈€鏂板湪涓?銆?銆屽紑鍚€氱煡浣跨敤鏉冦€嶆寜閽?鎵撳紑绯荤粺閫氱煡鐩戝惉璁剧疆)锛涢椤点€岄€氱煡涓績鈫掑井淇′唬鏀躲€嶆帴鍏ャ€?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb73锛夛細`cmd notification allow_listener` 鎺堜簣鍚?`cmd notification post` 娴嬭瘯閫氱煡 鈫?wechat_notif_log 璁板綍 `{濡堝, 鏅氶キ鍚冧簡鍚椻€`锛涢〉闈㈡樉绀恒€屽井淇′唬鏀?闄嶇骇)銆?銆屽凡浠ｆ敹閫氱煡 鍏?9鏉°€?鍒楄〃锛堟埅鍥撅級銆?- 璇存槑锛氫笉 hook 寰俊鏈綋锛屽畬鏁翠唬鏀堕渶 Xposed锛涙湰椤典负鍙瀛愰泦锛堥€氱煡鐩戝惉璁板綍锛夈€?

## 鍙楃洃瑙嗙殑搴旂敤 鍔熻兘鍖栵紙2026-12-11锛?- 搴旂敤璇︽儏銆屽彈鐩戣鐨勫簲鐢ㄣ€嶇敱绂佺敤琛屾敼涓哄彲鐢ㄥ紑鍏筹細寮€鍚啓鍏?/data/system/thanox/watch_apps锛堣搴旂敤鏁忔劅鏉冮檺浣跨敤琚洃鎺э級銆?- PermNotifyHook 鐩戞帶闆嗗悎 = perm_notify(鎴?*") 鈭?watch_apps锛涘懡涓晱鎰?op 璁板綍鍒?perm_log銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb75锛夛細watch_apps=com.google.android.apps.maps 涓?perm_notify 绌?鈫?鎵撳紑鍦板浘浠嶈褰?`maps FINE_LOCATION`锛坵atch 閾捐矾鐢熸晥锛夛紱UI 鍦?360鍎跨鍗＋璇︽儏寮€鍚€屽彈鐩戣銆嶁啋 watch_apps 澧炲姞 com.qihoo360.antilostwatch銆?

## 鍙楃洃瑙嗙殑搴旂敤 鍙鎻愰啋锛?026-12-11锛?- PermNotifyHook 鍛戒腑銆寃atch_apps 涓殑搴旂敤浣跨敤鏁忔劅鏉冮檺銆嶆椂锛屼粠 system_server 鍙戠郴缁熼€氱煡銆屽彈鐩戣锛?pkg> 浣跨敤浜嗘晱鎰熸潈闄?<op>銆嶏紙HIGh 棰戦亾 thanox_watch锛屾寜 pkg 15s 鑺傛祦锛夈€?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb76锛夛細watch_apps=maps 鎵撳紑鍦板浘 鈫?鏃ュ織 `remind posted: com.google.android.apps.maps FINE_LOCATION`锛沝umpsys notification 鏈?pkg=android channel=thanox_watch锛涢€氱煡鏍忔埅鍥炬樉绀恒€屽彈鐩戣锛歝om.google.android.apps... 浣跨敤浜嗘晱鎰熸潈闄?FINE_LOCATION銆嶃€?

## 寰俊浠ｆ敹 鏉ユ簮鍒嗙被锛?026-12-11锛?- NotifLog.entries() 缁撴瀯鍖?pkg/title/text)锛沇eChatCollectScreen 澧炲姞鏉ユ簮绛涢€?chips 鍏ㄩ儴/寰俊(com.tencent.mm)/鍏朵粬 + 璁℃暟 + 寰俊缁胯壊鏉ユ簮鏍囩锛涘垪琛ㄦ寜鏉ユ簮杩囨护銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb77锛夛細閫氱煡鐩戝惉鎺堜簣鍚?chips 鏄剧ず銆屽叏閮?200 / 寰俊 0 / 鍏朵粬 200銆嶏紝鍒楄〃鏉ユ簮鏍囩(clash/shell 褰掑叾浠?锛涙埅鍥剧‘璁ゃ€傚井淇℃《鐢辩湡瀹?com.tencent.mm 閫氱煡濉厖锛堝悓涓€ pkg 鍒ゅ畾锛夈€?

## 棣栭〉瑙嗚瀵归綈锛歋wap 鍙敤锛?026-12-11锛?- 棣栭〉 Mem/Swap 鍥句緥鍧囨樉绀恒€岀櫨鍒嗘瘮 + (鍙敤 X GB)銆嶏紝Swap 鍙敤鐢?/proc/meminfo SwapFree 璁＄畻銆傚榻?Thanox銆?- 鐪熸満锛坆d6e7d6b, vb78锛夋埅鍥撅細Mem 44%(鍙敤6.1GB) / Swap 0%(鍙敤4.0GB)銆?

## 鏉冮檺璁板綍鐐瑰嚮璺宠浆锛?026-12-11锛?- 鏉冮檺绠＄悊椤垫瘡鏉¤褰曞彲鐐瑰嚮 鈫?鎵撳紑璇ュ簲鐢ㄧ殑搴旂敤璇︽儏锛圓ppConfigScreen锛夈€?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb79锛夛細watch=maps 鐢熸垚璁板綍鍚庯紝鏉冮檺绠＄悊鐐?com.google.android.apps.maps 璁板綍 鈫?鎵撳紑鍏跺簲鐢ㄨ鎯咃紙搴旂敤淇℃伅/鍖呭悕 com.google.android.apps.maps锛夈€?

## 寰俊浠ｆ敹 鏉ユ簮鍒嗙被 UI 楠岃瘉锛?026-12-11锛?- 锛堢湡瀹炲井淇￠€氱煡闇€浠栦汉鏉ヤ俊瑙﹀彂锛屾晠鐢ㄥ彈鎺х瀛愶細灏嗛噰闆嗚褰曟潵婧愭敼鍐欎负 com.tencent.mm 浠ラ獙璇?UI 妗?鏍囩/绛涢€夛紝闅忓悗杩樺師锛?- 鐪熸満锛坆d6e7d6b, vb79锛夛細寰俊浠ｆ敹椤?chips銆屽叏閮?200 / 寰俊 200 / 鍏朵粬 0銆嶏紝鐐光€滃井淇♀€濅粎鏄剧ず寰俊琛屽苟甯︾豢鑹层€屽井淇°€嶆潵婧愭爣绛撅紱鎴浘纭銆?- 璇存槑锛氬疄鏃跺井淇℃《渚濊禆鐪熷疄 com.tencent.mm 閫氱煡锛涘垎绫?鎸?pkg 鍒ゅ畾锛岄€昏緫涓庘€滃叾浠栤€濅竴鑷达紙宸插弻鍚戦獙璇侊級銆?

## 鏌ョ湅鍏ㄩ儴搴旂敤 瑙嗚寰皟锛?026-12-11锛?- 琛屽浘鏍?44鈫?8dp銆佽璺濆姞澶с€佷粎鏄剧ず搴旂敤鍚嶏紙鏃犲寘鍚嶏級銆佺瓫閫?chip 鍔犲熬閮ㄣ€屸柧銆嶏紝涓?Thanox 涓€鑷淬€?- 鐪熸満锛坆d6e7d6b, vb80锛夋埅鍥撅細鏍囬/鈻戒笁鏂光柧/鈮￠粯璁も柧/48dp鍥炬爣/搴旂敤鍚嶈/搴旂敤闆?FAB锛屼笌 Thanox 鐗堝姣旈珮搴︿竴鑷淬€?

## 鏈€杩戞墦寮€ 瑙嗚瀵归綈锛?026-12-11锛?- 鍥炬爣 42鈫?8dp銆佷粎搴旂敤鍚嶏紙鍘诲寘鍚嶅壇琛岋級銆乧hip 鍔犲熬閮ㄣ€屸柧銆嶃€佽璺濆姞澶с€?- 鐪熸満锛坆d6e7d6b, vb81锛夋埅鍥撅細鏍囬/鈻戒笁鏂光柧/鈮￠粯璁も柧/鍏盢涓?48dp鍥炬爣/搴旂敤鍚嶈/寮哄仠/搴曢儴鏌ョ湅鍏ㄩ儴搴旂敤锛屼笌 Thanox 楂樺害涓€鑷淬€?

## 搴旂敤閿佽В閿佸巻鍙查〉锛?026-12-11锛?- 鏂板 AppLockHistoryScreen锛氬畬鏁村垪鍑?Stats 涓€屽簲鐢ㄩ攣 鈥︺€嶄簨浠?鏃堕棿+鍐呭)+姹囨€?鎴愬姛/澶辫触/鎷︽埅寮瑰嚭)锛涜缃€屽姛鑳藉叆鍙ｂ啋搴旂敤閿佽В閿佸巻鍙层€嶈繘鍏?tab6)銆?- 鐪熸満楠岃瘉锛坆d6e7d6b, vb82锛夛細椤甸潰鏄剧ず銆屽叡 8 鏉?路 鎴愬姛 2 路 澶辫触 2 路 鎷︽埅寮瑰嚭 1銆? 浜嬩欢鍒楄〃(濡?搴旂敤閿?com.activitymanager -> 鍏?/ 瑙ｉ攣鎴愬姛 / 瑙ｉ攣澶辫触)銆?

## 璁剧疆椤?鍔熻兘鍏ュ彛 琛屽浘鏍囷紙2026-12-11锛?- 璁剧疆銆屽姛鑳藉叆鍙ｃ€嶅悇琛屽姞宸︿晶鍥炬爣寰界珷(鍏ㄩ儴搴旂敤/鑷姩鍖?杩愯璁板綍/鍚庡彴杩愯闄愬埗/搴旂敤閿佽В閿佸巻鍙?锛屽榻?Thanox 琛屽浘鏍囬鏍硷紱淇濈暀 Xposed 鍔熻兘鐘舵€佸崱銆?- 鐪熸満锛坆d6e7d6b, vb83锛夋埅鍥撅細5 琛屽潎甯﹀浘鏍囧窘绔?+ 绠ご锛屼笅鏂?Xposed 鍔熻兘鐘舵€佽鏁板崱銆?

## 閫氱煡浜睆路鎸夊簲鐢紙2026-12-11锛?- NotifWakeHook 澧?per-app锛氳 /data/system/thanox/notif_wake_apps锛岄潪绌烘椂浠呰繖浜涘寘鐨勯€氱煡浼氱偣浜睆骞曪紱绌?鍏ㄩ儴锛堝彈鍏ㄥ眬 notif_wake 鎺у埗锛夈€備粠 String 鍙傛暟鍙栭€氱煡鍖呭悕銆?- App锛氳缃€屽姛鑳藉叆鍙ｂ啋閫氱煡浜睆(鎸夊簲鐢?銆嶁啋 AppToggleScreen(notifwake) 鍐欏悕鍗?tab7)銆?- 鐪熸満锛坆d6e7d6b, vb84锛夛細鍚嶅崟=com.tencent.mm 鏃跺彂 shell 閫氱煡 鈫?淇濇寔 Asleep锛堜笉浜級锛涙竻绌哄悕鍗曞悗鍚岄€氱煡 鈫?Asleep鈫扐wake锛堢偣浜級銆傛寜搴旂敤闂ㄦ帶鍙屽悜楠岃瘉閫氳繃銆?

## 搴旂敤璇︽儏 闅愬尶/閫氱煡浜睆 鐪熷紑鍏筹紙2026-12-11锛?- 璇︽儏銆岄殣鍖裤€嶅紑鍏斥啋鍐?hide_apps锛堟湰搴旂敤瀵瑰叾浠栧簲鐢ㄩ殣钘忥級锛涖€岄€氱煡浜睆銆嶅紑鍏斥啋鍐?notif_wake_apps锛堟湰搴旂敤閫氱煡鐐逛寒灞忓箷锛夈€傝嚦姝よ鎯呴厤缃」鍏ㄩ儴涓虹湡寮€鍏?鐪熻褰曪紙鍙楃洃瑙嗐€侀殣鍖裤€侀€氱煡浜睆鍧囨帴 hook锛夈€?- 鐪熸満锛坆d6e7d6b, vb85锛夛細360鍎跨鍗＋璇︽儏寮€銆岄殣鍖裤€嶁啋 hide_apps 澧?com.qihoo360.antilostwatch锛涘紑銆岄€氱煡浜睆銆嶁啋 notif_wake_apps 澧炲悓鍖咃紱娓呯悊鍚庢仮澶嶃€?

## 璁剧疆椤?鍒嗙粍澶?闂磋窛浼樺寲锛?026-12-11锛?- SectionHeader 瀛楀彿13/涓粦/涓婇棿璺?6涓?锛屽垎鍧楁洿娓呮櫚锛圱hanox 椋庢牸锛夛紱鍔熻兘鍏ュ彛 6 琛?鏂板 閫氱煡浜睆(鎸夊簲鐢?)甯﹀浘鏍囧窘绔犮€?- 鐪熸満锛坆d6e7d6b, vb86锛夋埅鍥撅細鍔熻兘鍏ュ彛/Xposed 鍔熻兘鐘舵€?鍒嗙粍娓呮櫚锛? 琛屽浘鏍?+ 绠ご銆?

## 鎵撳紑鍏朵粬搴旂敤 + launch 鍏滃簳锛?026-12-11锛?- 鏂板 OpenOtherAppScreen锛氬簲鐢ㄩ€夋嫨鍣?鎼滅储)锛岀偣閫夊嵆鎷夎捣璇ュ簲鐢紱鎷撳睍銆屾墦寮€鍏朵粬搴旂敤銆嶇璐存帴鍏ャ€?- AppOps.launch 澧炲己锛歡etLaunchIntentForPackage 涓?null 鏃剁敤 monkey 鍏滃簳鎷夎捣锛堣В鍐崇孩绫?queryIntentActivities 鍙楅檺銆乸m 鍥為€€鍒楄〃涓儴鍒嗗簲鐢ㄦ媺璧峰け璐ワ級銆?- 鐪熸満锛坆d6e7d6b, vb88锛夛細鎵撳紑鍏朵粬搴旂敤 鈫?鐐?123浜戠洏 鈫?top=com.mfcloudcalculate.networkdisk/.activity.LauncherActivity, pid 12300锛堟媺璧锋垚鍔燂級銆?

## 棣栭〉纾佽创瑙嗚寰皟锛?026-12-11锛?- 纾佽创鍦?56鈫?8dp銆佸浘鏍?28鈫?0dp銆佺綉鏍奸棿璺?2鈫?4銆佹爣绛句笂璺?鈫?锛岃鎰熸洿鎺ヨ繎 Thanox 棣栭〉銆?- 鐪熸満锛坆d6e7d6b, vb89锛夋埅鍥撅細鍔犻€?纾佽创+闅愮4纾佽创閰嶈壊/瀛楀舰涓?Thanox 涓€鑷达紙LSPosed/Magisk 妯箙涓虹郴缁熷脊绐楋紝闈炴湰 App锛夈€?

## 缁忓吀鍙屽紑 闄嶇骇瀛愰泦锛?026-12-11锛?- DualAppScreen锛氳鏄庯紙鍚屾椂杩愯涓ゅ疄渚嬩緷璧栫郴缁熷簲鐢ㄥ弻寮€/宸ヤ綔璧勬枡锛屾湰鐗堜笉鑷缓鍏嬮殕锛?銆屾墦寮€绯荤粺搴旂敤鍙屽紑璁剧疆銆嶆寜閽紙灏濊瘯 com.miui.securitycenter 鍙屽紑 Activity锛屽け璐ュ洖閫€绯荤粺璁剧疆锛夈€?- 鐪熸満锛坆d6e7d6b, vb90锛夛細鎷撳睍銆岀粡鍏稿弻寮€銆嶁啋 椤甸潰(闄嶇骇璇存槑+鎸夐挳)锛涚偣鎸夐挳 鈫?top=com.android.settings/.homepage.SettingsHomepageActivity锛堝洖閫€绯荤粺璁剧疆锛岃烦杞敓鏁堬級銆?

## 绉昏姳鎺ユ湪/涔栧阀妯″紡 璇氬疄璇存槑椤碉紙2026-12-11锛?- 鏂板 FeatureUnsupportedScreen锛氭爣棰?璇存槑鈥滄湰鐗堜笉鏀寔锛堥渶 Xposed/涓撴湁瀹炵幇锛夆€濓紝涓嶅仛鍋囧紑鍏炽€?- 鎷撳睍銆岀Щ鑺辨帴鏈ㄣ€嶃€屼箹宸фā寮忋€嶇璐寸偣鍑绘墦寮€璇ヨ鏄庨〉锛堟浛鎹㈠師 toast锛夈€?- 鐪熸満锛坆d6e7d6b, vb91锛夛細涓ょ璐村垎鍒墦寮€銆岀Щ鑺辨帴鏈紙鏈増涓嶆敮鎸侊級銆嶃€屼箹宸фā寮忥紙鏈増涓嶆敮鎸侊級銆嶈鏄庨〉銆?

## 鑼冨洿鍙樻洿锛氬井淇′唬鏀?鏃犻渶澶嶅埢锛堢敤鎴风‘璁わ紝2026-12-11锛?- 鐢ㄦ埛鏄庣‘鎸囩ず锛歚寰俊浠ｆ敹` **鏃犻渶澶嶅埢寮€鍙?*锛屼笉璁″叆瀵归綈鐩爣銆?- 鍥犳涓婃枃鍚勩€屽井淇′唬鏀躲€嶇浉鍏宠褰曚粎浣滆繃绋嬪弬鑰冿紱鐪熷疄 com.tencent.mm 鏉ユ簮鎹曡幏鐨勯獙璇佷笉鍐嶄綔涓哄畬鎴愭潯浠躲€?- 鍏朵綑瀵归綈椤癸紙7 涓?system_server hook銆佸簲鐢ㄩ泦鑱斿姩銆佸簲鐢ㄩ攣鍏ㄩ摼銆佹儏鏅ā寮忓鍔ㄤ綔銆佹潈闄愮鐞?鍙楃洃瑙嗐€佹墦寮€鍏朵粬搴旂敤銆佺粡鍏稿弻寮€闄嶇骇銆佽瑙夊榻愶級涓哄疄闄呬氦浠樿寖鍥淬€?

## 绯荤粺杩斿洖閿鑸慨澶嶏紙2026-12-11锛?- 涔嬪墠瀛愰〉/椤电鎸夌郴缁熻繑鍥炰細鐩存帴 finish 閫€鍒版闈紙缂?BackHandler锛夈€傚鐓у畼鏂?Thanox锛氶〉鍐呰繑鍥炴槸鍥炲埌棣栭〉锛堝悓 Activity pop锛夈€?- 淇锛歍hanoxApp 鍔?BackHandler(tab!=0)->tab=0锛汬omeScreen 鍔?BackHandler(sub!=null)->sub=null锛汱ockActivity 鍔犵┖ BackHandler 闃茶繑鍥炵粫杩囬攣灞忋€?- 鐪熸満锛坆d6e7d6b, vb92锛夛細浠诲姟娓呯悊椤佃繑鍥炩啋棣栭〉(鈽?Thanox Pro/涓€閿姞閫燂紝浠嶅湪 MainActivity)锛涜缃〉杩斿洖鈫掗椤碉紱棣栭〉杩斿洖鈫掗€€鍑哄埌涓婁竴灞傘€傚潎涓嶅啀璇€€妗岄潰銆?

## 鑼冨洿鍙樻洿锛氬崱鐗囨ā绯?鏃犻渶澶嶅埢锛堢敤鎴风‘璁わ紝2026-12-11锛?- 鐢ㄦ埛鏄庣‘鎸囩ず锛歚鍗＄墖妯＄硦` 涔?**涓嶅仛 / 鏃犻渶澶嶅埢**锛屼笉璁″叆瀵归綈鐩爣銆?- 璇ュ姛鑳藉畼鏂逛緷璧栫郴缁?Recents(鏈€杩戜换鍔? UI 鐨?hook锛圠auncher3/SystemUI 鐨?TaskView 鏂藉姞 RenderEffect锛夛紝鏈?App 涓嶅疄鐜帮紱纾佽创鐐瑰嚮浠呮墦寮€璇氬疄璇存槑椤碉紝涓嶅仛鍋囧紑鍏炽€?

