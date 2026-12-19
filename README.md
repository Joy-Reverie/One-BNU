# One BNU

北京师范大学非官方校园助手，Android 应用。登录时可选择北京校区或珠海校区，分别访问对应的统一认证、教务与校园服务；
没有中间服务器，账号和数据只留在本机。

[![Release](https://img.shields.io/github/v/release/Joy-Reverie/One-BNU?label=release)](https://github.com/Joy-Reverie/One-BNU/releases/latest)
[![CI](https://github.com/Joy-Reverie/One-BNU/actions/workflows/ci.yml/badge.svg)](https://github.com/Joy-Reverie/One-BNU/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/Joy-Reverie/One-BNU)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

> 个人开发，与北京师范大学官方无关。使用者需对自己账号的使用行为负责。

## 功能

- **课表**：周视图、课程详情、多学期切换，左右滑动或点周次切周；当天整列高亮，「现在」指针随时间走动，已上过的课洗淡；多位老师分周上课时只显示当周的老师；可选显示非本周课程
- **今日课表桌面小组件**：2×2 / 4×2 / 4×3 / 4×4 四种尺寸，跟随应用的深浅色、色系与界面风格；正在上的课下方有一只小猫沿进度条奔跑
- **成绩与 GPA**：官方 / 4.0 / 4.3 等多种绩点口径，按学期统计；缓考自动不计入，可手动勾选计算范围
- **考试安排**：月历与列表两种看法，含倒计时；可选把考试自动加入课程表，首页、小组件和日程提醒里也会有
- **空闲教室**：按周次或具体日期查询北京、珠海校区各楼空闲教室
- **校历与周次**：内置官方校历原图，可放大、保存到相册；周次与日期对照、假期要点
- **校园平面图**与楼宇索引
- **学籍信息**：身份证号等敏感字段不显示
- **培养方案**：北京校区课程中心入口，查看培养方案、教学手册与教学大纲
- **学分核算**：各学期学分按模块归类求和，归类可手动修改
- **离线可看**：联网取到的课表、成绩、考试等数据会缓存在本机，之后打开先显示缓存，再在后台更新；校外、流量或无网时也能查看
- **校内联系方式**：北京校区各部门公开办公电话
- **个人日程**：事件、时间、地点、备注，可按星期几重复，与课表一起显示在首页、课表和小组件里
- **上课提醒 / 日程提醒**：开始前 N 分钟提醒，可选通知提醒或闹钟提醒（锁屏全屏响铃，勿扰模式下只震动）
- **内嵌浏览器**：北京、珠海图书馆、门户、教务系统与课程中心，也可转系统浏览器打开
- **师大邮箱**：北京校区一键进入学生邮箱，免再次登录
- **师大云盘**：两校区都可直接进入 pan.bnu.edu.cn；勾选「记住密码」时自动登录，支持下载与上传
- **首页入口管理**：在「设置 → 首页 → 校园服务」挑选首页默认展示的入口，其余折叠在宫格下方
- **检查更新**：在应用内查询并安装新版本；联网启动时自动检查一次，可关闭
- **作息时间**：默认学校统一作息，可逐节调整上下课时刻
- **界面风格**：「经典」与「液态玻璃」两套，在「设置 → 外观」切换；Android 13 及以上有完整的折射效果，更早的系统自动简化
- **深浅色与色系**：跟随系统或固定浅色 / 深色，七套色系可选

## 截图

<table>
  <tr>
    <td><img src="docs/screenshots/login.png" width="200" alt="登录"></td>
    <td><img src="docs/screenshots/home.png" width="200" alt="首页"></td>
    <td><img src="docs/screenshots/schedule.png" width="200" alt="课表"></td>
    <td><img src="docs/screenshots/contacts.png" width="200" alt="校内联系方式"></td>
  </tr>
  <tr align="center">
    <td>登录</td><td>首页</td><td>课表</td><td>校内联系方式</td>
  </tr>
</table>

## 下载安装

在 [Releases](https://github.com/Joy-Reverie/One-BNU/releases/latest) 下载 `One-BNU-<版本>.apk` 安装，需要 Android 8.0 及以上。
每个版本附带 `.sha256` 校验文件：

```bash
shasum -a 256 -c One-BNU-<版本>.apk.sha256
```

之后的版本可以在应用内「我的 → 设置 → 版本 → 检查更新」直接下载安装。

所有发布包由同一把密钥签名，证书 SHA-256：

```
6E:DB:A4:54:AC:9D:F9:30:9C:BB:B3:0E:64:81:E0:0B:80:6A:50:E9:1B:9E:E3:08:0A:1B:95:F5:98:9D:CD:D7
```

可用 `apksigner verify --print-certs One-BNU-<版本>.apk` 核对。

## 隐私与安全

- 不设服务器。所有请求直接发往学校域名，只有「检查更新」会访问 GitHub 的公开接口，请求不带任何身份信息。
- 勾选「记住密码」后，账号密码经 Android Keystore 加密后仅存本机；Keystore 不可用时拒绝保存，不会降级为明文。
- 会话 Cookie 只在内存，退出应用即失效；本地缓存按校区隔离存放在应用私有目录，退出登录即清除。
- 关闭云备份（`allowBackup=false`）；内嵌浏览器不注入 JS 接口，不会在网页里自动填写账号密码，站外链接交给系统浏览器。
- 校外或使用流量时，北京教务与数字京师经学校 OneVPN 访问，复用已有登录，不需要再输一次密码。
- 权限：联网与网络状态；通知、精确闹钟、开机自启、忽略电池优化仅在开启提醒时用到；安装应用包仅用于应用内更新；
  Android 9 及以下保存校历图片时申请存储权限。拨号只唤起拨号盘，不申请通话权限。

实现细节见 [docs/architecture.md](docs/architecture.md)。

## 已知限制

- 北京与珠海两个校区的登录、数据与缓存相互独立。
- 空闲教室只反映教务排课占用，不含临时借用。
- 二次认证只支持短信方式，企业微信扫码未实现。
- 小组件后台刷新与师大云盘自动登录都依赖「记住密码」；换新设备需要短信验证时后台不会自动完成。
- 小米、华为等手机需在应用信息里允许自启动、将省电策略设为「无限制」，上课提醒才可靠。

## 参与贡献

构建方法、调试预览与项目结构见 [CONTRIBUTING.md](CONTRIBUTING.md)。安全问题请按 [SECURITY.md](SECURITY.md) 私下报告。

## 许可证

代码以 [GNU GPL v3](LICENSE) 发布。

`res/drawable-nodpi/` 下的官方校历图与校园平面图版权归北京师范大学，仅为方便学生查阅而内置；校内联系方式数据抄录自各单位公开网页。
小组件里奔跑的小猫描自 [RunCat 365](https://github.com/runcat-dev/RunCat365)（Apache License 2.0），见 [third_party/RunCat365](third_party/RunCat365/README.md)。
