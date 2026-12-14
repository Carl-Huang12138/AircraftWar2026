# 实验五　网络编程与联机对战

## 运行与验收

1. 用 JDK 21 运行独立服务端。在 Windows 双击 `server/Start-Server.bat`，看到 `Listening on /127.0.0.1:19055` 后保持窗口打开。停止服务请按 Ctrl+C。
2. 在两个 Android 模拟器安装相同的调试 APK。打开菜单，选择相同难度，点击「联机对战 · 联机榜」。两边分别输入昵称，地址保留 `10.0.2.2`。模拟器通过这个地址访问电脑的回环接口。
3. 甲先点「开始匹配」，确认显示等待且游戏未开始。乙再匹配，两端开始游戏。对照每端画面左上角的 SCORE 与另一端顶部的对手得分。
4. 一方先死亡后继续观察顶部的对手分数。另一方死亡时核对两端显示的姓名、分数与胜负。双方分数相同应显示平局。
5. 返回菜单，选择相同难度，进入「联机对战 · 联机榜」再点「联机榜」。两端应看到相同的前十名。重启服务端后可再次查询。用其他难度查询，榜单独立。
6. 再匹配一局，一端提前返回菜单，另一端应收到离开提示。未完成的对局不入榜。关闭服务端仍可使用原有「开始游戏」和「查看排行榜」。

本机已有 Shared_API_36 时，在 PowerShell 中可以这样启动两个临时实例。请先确保 5554、5556 端口空闲，运行目录为项目根目录。

```powershell
. D:\Android\android-env.ps1
.\gradlew.bat :app:assembleDebug
foreach ($port in 5554,5556) {
    Start-Process "$env:ANDROID_HOME\emulator\emulator.exe" -ArgumentList "-avd Shared_API_36 -port $port -read-only -no-snapshot"
    Start-Sleep -Seconds 3
}
foreach ($port in 5554,5556) {
    $device = "emulator-$port"
    adb -s $device wait-for-device
    while ((adb -s $device shell getprop sys.boot_completed) -ne '1') { Start-Sleep -Seconds 2 }
    adb -s $device install -r app\build\outputs\apk\debug\app-debug.apk
    adb -s $device shell am start -n edu.hitsz/.MenuActivity
}
```

## 代码与通信流程

- `MenuActivity` 读取难度、音乐开关、昵称及服务器地址。单机流程沿用实验四的 SQLite 排行榜。
- `BaseGame.run` 在每帧逻辑执行前后比较分数，向主线程发送 SCORE 事件。死亡帧直接使用 GAME_OVER 携带的最终分数。
- `MainActivity` 等到 START 才启动游戏。死亡时发 DEAD，保持连接接收对方更新，收到 END 统一结算。
- `OnlineClient` 使用 TCP 长连接，独立读线程与串行写队列，主线程 Handler 更新界面。每 4 秒发送心跳，15 秒读超时。断线后返回菜单重新匹配。
- `server/BattleServer.java` 按难度配对，记录双方得分与死亡状态。仅双方死亡才追加到工作目录的 `online-scores.tsv`。按难度保留最高十条成绩供查询，同一玩家多局可重复入榜。
- 联机榜用单独的短连接查询。服务端由本机运行，未部署公网。协议为 UTF-8 文本，每条消息一行，适用于可信的课程演示环境。分数由客户端上报，未实现防作弊、断线续局或账号认证。

| 客户端发送 | 服务端响应 |
| --- | --- |
| JOIN 难度 昵称 | WAIT 或 START 对手昵称 |
| SCORE 分数 | 向对手转发 SCORE |
| DEAD 分数 | 先死亡时通知对手 DEAD，双方死亡时分别返回 END 本人得分 对手得分 保存状态 |
| RANK 难度 | RANKS 后接制表符分隔的榜单 |
| PING | PONG |

## 服务端自测

使用空的临时工作目录启动服务端以隔离测试成绩。另开终端，用 JDK 21 执行 `java server/BattleTest.java`。测试覆盖跨难度隔离、实时得分、先死亡后继续收分、结算顺序、零分平局、排名与提前离开。测试会写入两条普通难度成绩和两条困难难度成绩。
