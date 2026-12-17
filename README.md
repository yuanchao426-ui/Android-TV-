# 荣耀 M321 电视提词器测试版

功能：黑底白字、横屏全屏、自动向上滚动；遥控器 OK/确认键暂停或继续，上键加速，下键减速。无需网络、麦克风或电脑常开。

## 编译
1. 将本项目中的全部文件和文件夹上传到 GitHub 仓库根目录。
2. 打开仓库 Actions，等待 `Build Android TV APK` 运行完成。
3. 打开成功的工作流记录，在 Artifacts 下载 `honor-m321-tv-teleprompter`。
4. 解压后得到 `app-debug.apk`，传到电视盒子安装。

最低版本设为 Android 9（API 28），实际兼容性以荣耀 M321 实机测试为准。
