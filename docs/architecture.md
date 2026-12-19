# 技术说明

本文记录 One BNU 与学校系统对接的关键细节，以及几处不那么显然的实现选择。目录结构见 README。

## 登录：统一身份认证（CAS）

与网页端同一套流程，全部在应用内完成，没有中间服务器：

```
GET  /cas/login?service=…            取 lt / execution / 表单 action
POST /cas/rsa                        取本次会话的 RSA 公钥
ul = RSA(用户名)，pl = RSA(密码)，rsa 留空
POST /cas/secondAuth  method=check   探测是否需要二次认证
       ├─ info == "noAuth"           直接提交登录表单
       └─ 否则 info 为打码的手机号
            POST … method=send       下发短信验证码
            POST … method=login&code 校验验证码
POST /cas/login?service=…            CASTGC 落地，之后凭票据 SSO 进各子系统
```

RSA 与网页端的 JSEncrypt 一致：512 位公钥、PKCS#1 v1.5、Base64 输出（`core/crypto/RsaCrypto.kt`）。
公钥跟着 JSESSIONID 走，必须在取完登录页之后、同一个 Cookie 会话里请求。

2026 年 10 月之前服务端用的是 `rsa = strEnc(用户名 + 密码 + lt, "1", "2", "3")`、`ul`/`pl` 为明文长度；
切换后旧方案会被拒绝为「密码解析错误」。`strEnc` 是非标准三重 DES（`/cas/comm/js/des.js`），逐位移植在
`core/crypto/KingoDes.kt`，现在只在取不到公钥时兜底，以防服务端回滚。

二次认证只实现了短信方式；网页端另有企业微信扫码，应用内未做。

## 设备标识

认证服务靠 `devInfo` Cookie 认设备，不认识的设备要求短信验证。这份记号必须跨进程留存
（`core/store/DeviceIdentity.kt`），否则每次启动都是「新设备」。登录表单里的 `device` 字段网页端用的是
浏览器指纹，这里换成**安装时生成的随机值**：同一台设备保持一致，又不采集任何硬件信息，清除应用数据即可切断关联。
「我的 → 设置 → 网络诊断」可以查看并重置。只有认证主机自己下发的 `devInfo` 会更新这份记号。

`core/net/BnuCookieJar.kt` 是内存态 Cookie 罐，按 (域, 名字, 路径) 存：OneVPN 代理下 wengine 自己与被代理的教务、
门户在同一主机的不同路径上各有一枚 `JSESSIONID`，按 (域, 名字) 存会互相覆盖。`CASTGC` 一律收窄为认证主机的
host-only Cookie。退出登录先清本地 Cookie，再带着注销前那份 Cookie 到后台线程请求 `/cas/logout`（主线程发不出去）。

## 明文与重定向

`http://zyfw.bnu.edu.cn/` 会 302 到 **明文的** `http://cas.bnu.edu.cn/cas/login?…`。应用默认禁止明文流量，
只对确实没有 HTTPS 的教务与图书馆主机放行（`res/xml/network_security_config.xml`），跟随这一跳会被 Android
的明文策略掐断，表现为登录最后一步失败、SSO 进教务读不到数据。校园网可直连教务时继续使用原地址；
蜂窝网络或直连 80 端口不可达时，`ZyfwApi` 将教务请求切换到学校 OneVPN 的 HTTPS 代理，代理会话和内层 CAS
票据都在应用侧完成。

解决办法不是把认证站点也加进明文白名单，而是 `core/net/Http.kt` 自己接管重定向，在跟随之前做**单向协议升级**：
能用 HTTPS 的北师大主机一律改走 HTTPS，只有 HTTP 的那几台保持原样（`BnuHosts`）。内嵌浏览器同样处理。

教务系统（KINGOSOFT）大量页面以 GBK 返回且不带 charset 头，`Http` 先按 UTF-8 试解，出现替换字符再按 GBK。

## 数据来源

| 功能 | 接口 | 说明 |
|---|---|---|
| 课表 | `wsxk/xkjg.ckdgxsxdkchj_data10319.jsp` | 课程类别列存在时保留官方原文；按课表学期缓存 |
| 课表（网格） | `student/wsxk.xskcb10319.jsp` | 只在有多位任课教师的课时请求；与列表视图拼成一份快照，用来把老师按周对到每次安排上 |
| 选课结果 | 网上选课结果页面的候选入口 | 解析官方课程号 → 课程类别，作为学分核算的兜底来源 |
| 成绩 | `xscj.chkdgxscjyxxjd_data.jsp` | 按列名而非列序定位；含「课程性质」 |
| 考试 | `DataTable.jsp?tableId=2538` | |
| 空闲教室 | 教室课表取补集 | 北京、珠海均可用；只反映排课占用 |
| 学籍 | `STU_BaseInfoAction.do`（XML） | 身份证号、准考证号等敏感字段不展示 |
| 培养方案要求 | `DataTable.jsp?tableId=6033` | 学分核算里有数据时附带显示 |
| 培养方案课程模块 | `DataTable.jsp?tableId=5327008` | 有数据时优先作为学分归类依据 |
| 课程中心 | `kczx.bnu.edu.cn` `jw-pyfa` SPA | 官方实时页面；用于查看个人培养方案、教学手册、教学大纲，不把网页内容复制进应用 |
| 校历 | 无接口 | 手工录入，见 `data/model/OfficialCalendar.kt` |
| 作息时间 | 无接口 | 默认 `Settings.PERIOD_TIMES` 按学校统一作息生成，可在设置里逐节自定义 |

解析全部在 `data/parse/Parsers.kt`，用 Jsoup；单元测试的样本在 `app/src/test/resources/fixtures/`，已脱敏。

教务数据一律**缓存优先**（`AcademicRepository` + `CachePolicy`）：

- 有本地快照就直接返回快照，**空结果也是一种快照** —— 「这一轮没有你的考试」本身就是答案，
  不该每次进页面都重新连一次教务。旧写法把「空」判成「没有缓存」，蜂窝 / 校外因此一直转圈最后报错。
- 写入仍有保护：有内容就写；结果为空时只在还没有任何有内容的快照时才写，教务的瞬态空响应不会抹掉好数据。
- `dataMutex` 只锁**真正发请求**的那一段。读快照在锁外，登录后那一轮预取（十几个串行请求）不会把页面一起堵住。
- 预取（`prefetchBasicDataInBackground`）跑在仓库自己的后台作用域里，一次会话只跑一遍；它以前挂在 Root 的
  `LaunchedEffect` 上，旋转一次屏幕就整轮重来。退出登录、换账号后 `resetPrefetch()`。
- 课表、成绩、考试三页在拿到快照后由各自的 ViewModel 在后台再取一次（`refreshInBackground`）：
  成功就静默替换、提示消失；失败保留快照与提示，不弹错误。
- 打开「考试加入课程表」后，课表页每次进入都会经 `ExamSync` 把各轮考试查一遍（半小时内查过就不重复）：先交出本地快照，
  再真的向教务要轮次和每一轮的安排。没连上时课表页顶上有一行提示，点一下重试。
  教务答了空表、为防瞬态空响应才留着旧快照的，用 `DataFreshness.answered` 区分，不算没连上。
- `ZyfwApi.ensureSession` 在蜂窝下先走 OneVPN 代理、失败再试一次直连；两条都失败后进入 2 分钟退避，
  期间直接抛 `UNREACHABLE_MESSAGE`，不再每个接口各等一次超时。

课程中心的入口是 `https://kczx.bnu.edu.cn/www/dd/vue/spa/jw-pyfa#/`。
它受北京 CAS 保护，且方案、手册、大纲会随学校发布和个人权限变化，因此 `CultivationPlanScreen` 只提供一个原生目录页，
由受限的 `WebScreen` 打开官方实时页面；不做 HTML 抓取、离线内置或导出。

北京校区已有 CAS 会话时，`OneVpnSso` 先访问课程中心的 `www/public/home/cas-bnu` 桥接页，
再从其中提取并校验课程中心自己的 CAS service，调用当前 CAS 的标准 `sso(service)` 建立会话，最后加载官方直连地址。
这样不依赖 OneVPN 网页端的 JavaScript Cookie 桥接，也不会把密码传给 WebView。

### 校外与流量：OneVPN（wengine）代理

旧教务只监听 HTTP 80，蜂窝网络下常常不通；门户在校外也会把访问者送去 OneVPN。因此数据接口（`ZyfwApi`）、
「教务系统」与「数字京师」网页入口在这些网络下都走 `OneVpnSso.proxyUrl(...)` 这条代理路径。以下规则来自 2026-09-13 用真实账号逐跳实测：

- **两层登录。** 取代理地址被送到 `/login`，表示还没有 VPN 会话；VPN 登录后再取同一地址，被送到代理路径下的
  `…/cas/login?service=…`，表示 VPN 已通、是上游教务自己在要求 CAS 登录（wengine 把它的跳转改写成了代理地址）。
  `OneVpnSso.establishLocked` 围着目标地址循环，按跳转补哪一层（`loginToVpn` / `loginUpstream`），
  代理路径内部的普通跳转（`casLogon` → `frame/homes.html`）照常跟随。
- **VPN 登录的成功标志是一个 200 空响应。** `/login` → 代理 CAS 中转 → 北京 CAS 直接为
  `https://onevpn.bnu.edu.cn/login?cas_login=true` 签票 → `/login?cas_login=true&ticket=…` →
  `/wengine-vpn-token-login?token=…` 返回 200、空 body、没有 Set-Cookie——会话此刻已经挂在客户端手里那枚
  `wengine_vpn_ticket` 上。**绝不能再请求 `/token-login`**：同一个 token 会被消费第二次，而 OneVPN 是单会话，
  第二次登录把第一次踢掉，手里的票据就成了 `/login?logoutByOther`。1.9.14–1.9.36 的「代理会话未能建立」、
  网页「访问被拒绝」、门户「登录后又回到登录页」都是它。
- **建会话与加载页面必须用同一个代理地址。** 交原始明文地址会先直连 80 端口、超时后落回 CAS 登录页（白屏）。
- **WebView 与 OkHttp 共用同一枚票据。** `syncCookiesToWebView(includeOneVpn = true)` 把应用侧票据交给 WebView；
  WebView 若自己完成了一次 VPN 登录（落到那个 200 空页），`syncOneVpnTicketToOkHttp` 把新票据交回来并让教务会话重建。
  应用侧已有会话而 WebView 仍被送去 `/login` 时，只重新同步票据、回到代理页，不再登录一次。
- **门户走代理。** `PortalSso` 发现门户入口跳去 OneVPN 时，先用 `OneVpnSso.ensureVpnSession` 建好 VPN 会话，
  再经代理完成 OAuth 换 token；`WebScreen` 随后直接打开代理路径下的门户首页，accessToken 种在代理路径上，
  WebView 不再自己跑 OAuth。校园网下门户不经代理，流程不变。
- 上游站点的 Cookie 保存在 wengine 服务端，客户端向代理 CAS 注入 CASTGC 无效。
- 同步 Cookie 时，`CASTGC` 强制为 `cas.bnu.edu.cn` 的 host-only Cookie，并清除旧版可能遗留的
  `.bnu.edu.cn` 跨子域副本，不能发送给 OneVPN 或门户。

「师大邮箱」入口（`core/net/MailSso.kt`）照数字京师首页「邮件」卡片的做法：带门户 accessToken 调
`gateway/sems-tp-nup/card/email/integration/getEmailInfo`，取回一条一次性的网易企业邮箱免密链接
（`entry.qiye.163.com/login/ssoLogin?sso_token=…`）在 `WebScreen` 里打开，手机 UA 落在 `mailh.qiye.163.com/m/`；
只在这一入口放行 `*.qiye.163.com`，其余站外链接仍交给系统浏览器，链接拿不到时落到学校域名下的学生邮件系统入口。
校外时接口与门户一样走 OneVPN 代理。另外，校外经代理打开门户页面时，门户脚本的 `document.cookie` 被 wengine 接管为
每站一份的「虚拟 Cookie」（`/wengine-vpn/cookie?method=get|set`），`PortalSso` 换到 token 后同时把它写进这份罐子，
门户才认得已登录（否则页面会再走一遍 OAuth、停在代理出来的统一认证登录页）。

「师大云盘」入口（`core/net/PanSso.kt`）：`pan.bnu.edu.cn` 是联想 Filez 企业网盘，没有接统一认证
（`/v2/authlogin/get?name=marne_sso_configs` 返回空表），账号密码与数字京师相同。应用照它手机版页面 `/H5` 自己的登录流程走一遍：
`GET /v2/system/get_publickey` 取 PEM 公钥 → 密码做 RSA PKCS#1 v1.5 加密（与页面里的 JSEncrypt 一致）→
`POST /v2/user/login`（`user_slug`、`password`、`auto_login=false`、`bind_type=false`、`timesid=0`）。会话由服务端下发成
`X-LENOVO-SESS-ID` 与 `S` 两枚 Cookie，再调 `/v2/user/info/get` 核实并取回 `uid`、`account_id`。页面的路由守卫与请求拦截器
都从 `document.cookie` 读这四个值，并把会话拼进每个接口的查询串，所以写进 WebView 的一律是 host-only、`Path=/`、**不带 HttpOnly**
的 Cookie。WebView 里已有的会话仍有效就接着用；4xx 或 `state` 不为 200 算拒绝，这份凭据（只记 SHA-256 摘要）本进程内不再重试，
拿不到会话就照常打开 `/H5`，由网盘自己的登录页兜底。换账号时这几枚 Cookie 立即作废（`PanSso.expiredCookies`）。
北京、珠海两个校区都有这个入口，各用本校区保存的账号登录。两个校区进的是同一个网盘，内嵌页的 Cookie 又是共用的，
所以切换校区时同样作废这几枚 Cookie（`ServiceLocator.selectCampus`），免得接着用另一个校区那个账号的会话；
被拒的凭据按摘要各记各的，来回切换校区也不会重试。
下载是页面 `window.open(/v2/dl_router/databox/<编码后的路径>?…)`，会话同样在查询串里；文件列表里页面会先用 XHR 探一次这个地址，
只有请求在网络层失败（按页面逻辑，是跨域读不到）才 `window.open`。内嵌页不开多窗口（`supportMultipleWindows` 保持默认的 false），
`window.open` 就在同一个 WebView 里跳转，附件响应交给 `DownloadListener`，再转系统 `DownloadManager`（`ui/web/WebFiles.kt`）。
探测请求可能拖过点按手势的有效期，所以云盘入口放开 `javaScriptCanOpenWindowsAutomatically`，免得这一下被弹窗拦截吞掉。
上传是页面的 `<input type=file multiple>`，由 `onShowFileChooser` 拉起系统文件选择器。文件进出只在云盘入口开启。

教务系统等普通 CAS 入口不直接把 CAS 登录页交给 WebView：`WebScreen` 先用当前
`SessionAuthenticator` 在应用侧完成一次标准 SSO，取得目标站点的会话 Cookie 后再加载最终地址。数字京师与珠海门户
使用的是官方 OAuth CAS 流程。北京门户可由 `PortalSso` 从 CAS authorize 回调中取一次性 code，再调用门户自己的 token 接口换取
`accessToken`；珠海门户入口固定为 `/nup/`，因入口前有 aTrust challenge，改由 WebView 执行官方回调脚本。两者都只复用
当前 CAS 会话，不在网页中填写账号密码；门户 token 若存在，只以门户专属 Cookie 交给网页脚本。
整个过程复用应用已有的认证会话，不保存或向网页填写账号密码。

认证网络请求使用有限连接、读取和总超时；超时会回到可重试的登录提示，避免弱网或代理异常时界面永久停在加载状态。门户 WebView
在确认 accessToken 已同步后会检查页面主体是否为空，遇到脚本或 Cookie 瞬态失败会自动重载；
token、Cookie、空白页、跨设备引导四类情况各有一次性重载，互不叠加。
校园服务里的北京数字京师入口把 WebView UA 设置为桌面浏览器，并先加载学校官方 OAuth 回调页；门户自己的 `cas.html`
在同一 WebView 上写入专属 accessToken 后再回到电脑端首页。后台已有 OAuth 预热只作加速，失败不会让 WebView 直接打开空壳。
若服务端仍返回跨设备引导页，应用只设置官方页面要求的本地访问偏好，再回到电脑端首页，不向页面注入账号或密码。

登录成功或应用启动后，`OneBnuRoot` 先调用 `ServiceLocator.ensureSession()`：手上没有 CAS 会话（冷启动只剩离线快照时的
常态）而本机存有凭据，就在 IO 线程静默重登一次，否则网页入口一点就回到统一认证登录页。拿到会话后再通过 `SsoWarmup` 依次预热北京门户、教务和课程中心
的服务会话；预热失败不会阻塞首页，点击入口时仍会按需重试。同步到 WebView 的只包含对应目标站点 Cookie，`CASTGC`
仍严格限制在 CAS 主机。

珠海当前使用独立的 `cas.bnuzh.edu.cn`，而课程中心的北京入口和旧 OneVPN 登录中转明确指向 `cas.bnu.edu.cn`。
在学校没有明确提供跨域委托前，应用不会把珠海凭据或 CAS 票据送往北京认证域；珠海门户则使用珠海自己的 `/nup/` OAuth 回调。
师大云盘不是认证域：它只认自己的登录接口，珠海账号同样登得上，所以珠海的云盘入口用珠海保存的账号走同一套登录。

## 离线快照

`core/store/OfflineCache.kt` 按校区保存应用私有快照。登录成功后，`OneBnuRoot` 后台预热学期、各学期课表、成绩、考试轮次与安排、
教室索引、学籍、培养方案模块和毕业学分要求；每个请求成功才写入，失败时由 `AcademicRepository` 使用同一解析器回退最近快照。
学籍缓存只保存已经过字段白名单处理的展示模型，不保存接口原始 XML。退出登录或切换账号会清除对应校区快照，系统备份与设备迁移也不包含这些文件。

## 成绩与绩点

教务有时将缓考暂记为 `0` 分，并在备注、考核方式或单列的「成绩状态」中写出「缓考」。解析器将这些状态合并进
`Grade`；`Grade.isDeferredExam` 在所有绩点口径之前优先排除，因此即使教务同时返回 `0` 绩点也不会影响 GPA 或加权均分。

「成绩 → 计算范围」允许用户取消勾选当前口径下可计算的课程；选择只保存在本机的 `Settings.gpaExcludedCourseKeys`，
键为课程标识的 SHA-256，不含姓名、学号。缓考和无可用绩点记录不可手动重新纳入，新增成绩默认纳入。

## 课表缓存与桌面小组件

应用每次成功加载当前学期课表就写一份到本机（`core/store/ScheduleCache.kt`，只含课程、时间、地点、教师），
小组件只读缓存渲染。后台刷新走 JobScheduler（`widget/WidgetRefreshJob.kt`）：缓存超过 6 小时或手动点刷新时
用已保存的账号静默登录拉一次；没保存密码或需要短信验证时只提示打开应用。

后台任务不设「有网络」约束——国内网络常通不过系统的联网校验，设了条件任务永远等不到，改为没网时快速失败并在小组件上提示。
半小时一次的系统周期更新只重绘、不联网，用来跨零点翻页和更新「进行中 / 已结束」标记；此外 `TodayWidgetProvider.scheduleTick`
用一个非精确定时在下一个变化点重绘：没课在上时是下一个上下课时刻，有课在上时是下一个整分（`TodayWidgetModel.nextTick`）。

进行中的那节课下面有一条进度轨道（`layout/widget_track.xml`），一只小猫沿着它向右跑，位置是这节课已过去的比例
（`Row.progress`），所以进行中每分钟要重绘一次。RemoteViews 不能自定义 View 也不能按比例摆放：小猫是 `ProgressBar`
的不确定进度动画 —— 桌面小组件里只有它会自动播放帧动画 —— 帧是 RunCat 365 的 5 帧剪影描成的矢量图（`scripts/gen_cat_frames.py`，
许可见 `third_party/RunCat365/`）；位置按小组件宽度算成像素、用容器的左内边距推过去，已走过的填充在 Android 12 及以上用
`setViewLayoutWidth` 设宽度，更早的系统只留底线与小猫。轨道占掉 `TRACK_DP` 的高度，算能放几行时一并扣掉。

四种尺寸对应四个 provider（启动器要求每个默认尺寸是独立的 receiver 类）。MIUI 在未授权「桌面快捷方式」时会把
`requestPinAppWidget` 静默吞掉且没有公开的申请接口，`widget/MiuiShortcutPermission.kt` 通过 AppOps 10017 读状态并
跳到 MIUI 的权限编辑页；其他情况给手动添加步骤。

## 上课提醒与日程提醒

每次只向 AlarmManager 登记**一个**定时（下一次需要提醒的时刻，`core/notify/ClassReminder.kt`），到点送达后再登记下一个；
课表缓存或日程变动、开机、时区 / 时间变化、应用升级后重算。Android 12 上若「闹钟和提醒」权限未开则退回非精确定时。

课程与日程是两个平级开关（`Settings.remindClasses` / `Settings.remindEvents`），共用一个提前时间；
两个都关掉才会取消系统里的定时。1.9.3 及更早版本「日程也提醒」是挂在总开关下的子项，
`Settings.migrateReminderSwitches` 按「用户此前实际收到哪几类提醒」迁移一次。

日程随时能加，所以「下一次」不是简单的 `开始时刻 − 提前时间`（`core/notify/ReminderPlanner.next`）：

- **提醒点已过、但事项还没开始**就立刻提醒。否则在开始前 5 分钟添加的日程（提前时间 10 分钟）会被整条跳过。
- 立刻提醒会被反复算出来，所以送达前先把「已提醒到哪一刻」记进 `Settings.lastRemindedStart`（被提醒事项的开始时刻），
  重排时一律排除不晚于它的事项 —— 少了这一步就会一直响。
- 通知与闹钟的「N 分钟后开始」按**真实剩余时间**算（`ClassReminder.remainingLabel`），不照抄提前时间，
  不足一分钟写「即将开始」。

两种送达方式（`core/store/ReminderStyle.kt`，「我的 → 提醒 → 提醒方式」）：

- **通知提醒**（默认）：`setExactAndAllowWhileIdle` 登记，到点发一条高优先级通知，按通知音量响一声。
- **闹钟提醒**：改用 `setAlarmClock` 登记 —— 系统把它当作用户可见的闹钟，Doze 不延后，状态栏显示闹钟图标，
  国产 ROM 对这一类定时的拦截也最轻。到点由 `core/notify/AlarmService`（前台服务，`mediaPlayback` 类型）以
  `USAGE_ALARM` 循环播放系统闹铃并震动，通知带全屏意图：锁屏或灭屏时直接弹出 `ui/notify/AlarmActivity` 并点亮屏幕，
  亮屏时是横幅加「停止」。两分钟没人理会自动停，`MediaPlayer.setWakeMode` 与服务自持的唤醒锁保证灭屏期间不被 CPU 休眠掐断。

  停止有四条路，任何一条失效都还有别的：通知上的「停止」（走 `AlarmStopReceiver` 广播 + `stopService`，不受后台启动限制）、
  锁屏全屏页上的大按钮、「我的 → 提醒」卡片上的「停止」（响铃时「试一下」就地变成它）、两分钟自动停。
  亮屏且应用在前台时系统只会把全屏意图降级成横幅，若用户还关掉了通知权限就没有可点的「停止」，所以前台时直接把全屏页拉起来。
  重复拉起不会叠加：`onStartCommand` 先 `stopPlayback()` 再起新的，全程只有一个 `MediaPlayer`。
  勿扰模式（`currentInterruptionFilter != INTERRUPTION_FILTER_ALL`）下不出声，只震动，通知里写明原因。

定时始终由系统 AlarmManager 保管，应用进程被清理不影响到点；精确闹钟触发时系统会给应用一段临时白名单，后台也能拉起前台服务。
真正能挡住提醒的只有 ROM 级别的「强制停止」，所以卡片上保留了忽略电池优化的入口。前台服务万一起不来（系统拒绝后台启动），
`ClassReminder.deliver` 会退回普通通知，不让这一条整个丢掉。

## 课表网格

行高按屏幕档位取默认值，横屏改为「一天 12 节尽量落进一屏」并有下限，再乘用户双指缩放的倍数（`ui/schedule/ScheduleLayout`，
倍数跨启动记住）。左侧刻度每格是节次号 + 上课 + 下课时刻；三行放不下时（横屏压缩、缩到最小、系统字体调大）
按 `gutterDetail` 逐级降为「节次 + 上课」和「只有节次」，宽度按实际字号倍数放宽至多 1.5 倍 —— 宁可少显示一行，
也不把时刻裁掉半截。

本周「今天」那一列上叠一层「现在」指针（`ui/schedule/NowIndicator.kt`）：指针以上到网格顶端蒙一层页面底色，把已经上过的课洗淡；
指针本体是主色细线加左端带光晕的圆点。纵向位置与日程用同一套 `PeriodMapper.position` 换算，因此落点与日程定位一致
（课间并入前一节的行，午休等长空档贴下一节上沿）。时钟 `rememberMinuteClock` 每到整分刷新一次并在回到前台时校准，
以 `State` 的形式往下传、只在绘制 lambda 里读，分钟一跳只重绘指针那一层，七列格子不重组；跨过零点时顺带让 ViewModel 重算「今天」。

### 分周任课

列表视图把一门课的老师写成「王明;李华」，分不出谁上哪几周。网格视图每门课一个 div，写作「课程名 / 老师 / 2-5,7-8[7-8] / 地点」
（周次不带「周」字，方括号里是节次）。`data/parse/ScheduleGridParser` 以课程名 / 课程号为锚点切开每格文字，认出的老师限定在
这门课的教师名单里，周次认「2-16[1-2]」与「2-16周」两种写法；表头「星期一 … 星期日」定星期，方括号里的节次定节次，
据此与列表视图的每次安排按「星期 + 节次 + 周次」对上，同一时段几位老师按周穿插也分得开。
一格里老师与周次交替出现、个数相同就按顺序两两配对。结果挂在 `ClassSession.teachers`
（`TeacherWeeks`）上，`Course.teachersOn(session, week)` 取当周老师，对不上时退回整门课的名单，不做猜测。
格子在课名至少还有两行时多写一行当周老师；课程详情列出每位老师与周次，标出所看那一周的老师。

## 个人日程

存在应用私有目录的 `personal_events.json`（`core/store/PersonalEventStore.kt`），不上传、不同步。重复规则以 `repeat`
（星期几数组）和 `until` 字段存储，旧数据没有这两个字段照常读。课表网格里日程不按整节占格，而是按起止时刻在行内线性定位、按时长取高（`data/model/PeriodMapper.position`：
第 k 节占 [k-1, k)，10 / 20 分钟的课间算进它前面那一节的行里，这样同样一小时的两段日程高度基本一致；
午休与晚上开课前这类超过 30 分钟的空档不并入，否则整个下午会被挤扁，落在里面的时刻贴到下一节上沿，作息之外贴两端）；重叠判定用真实时间区间，首尾相接的两条日程各自显示，
真正重叠的才归为一簇、一次显示一个（`ui/schedule/ScheduleLayout.groupColumn`）。课程仍按整节占格。

## 学分核算

归类依据按优先级：用户手动指定 > 课表自带的官方类别 > 各学期培养方案模块 > 课程中心 / 成绩单的
「课程性质」> 网上选课结果（兜底）> 推断（`data/model/CreditLedger.kt` 的 `CategoryRules`）。培养方案模块按每个
课表学期查询并合并，避免只用当前学期导致往年课程被粗略推断。公共课先按课程名称识别；这是为兼容珠海校区公共课
不统一使用 `GRA` 前缀的情况。官方「专业选修」归入「专业拓展」，「专业必修 / 学位必修」归入「学位专业」。
「重修」显示但不计学分，手动归类存本机（`CreditCategoryStore`）。

成绩页的 GPA（`data/model/GradeScale.kt`）对多次修读只计最后一次：同一课程号（无课程号时按课程名 + 学分）下存在更晚的
记录、且本条不及格或更晚那条标了「重修 / 补考」，本条不计绩点、学分也不重复算；全部及格的同号课程（如每学期都修的
「形势与政策」）各自计入。各学期卡片按学年、学期数值排序，不按标签字串。

## 首页校园服务

入口按校区各一份（`ui/home/HomeScreen.kt` 的 `serviceEntries`），每个入口有稳定键 `key`，改名、换图标、调顺序都不动它。
首页收起时整行整行地展示，上限是列数 × 行数（`ui/home/ServicePinning.kt` 的 `pinnedServiceLimit`）：列数跟宫格一样取
`ScreenInfo.serviceColumns`（手机竖屏四列、很窄的三列，小平板竖屏六列，横屏和大屏八列），行数取 `ScreenInfo.serviceRows`
（手机竖屏即 Compact 三行，其余两行），所以手机上是 12 个、平板横屏是 16 个；转屏、分屏后按新窗口重新算。其余的接在后面、收在宫格下方的箭头里；
展开是同一张宫格往下长，半满那一行的空位原地淡入，不另起一段。宫格在列表底部，展开时顺手把卡片滚进视野。

设置里挑的是「默认展示」哪些入口，存在本机、按校区分开的 `Settings.pinnedServiceEntriesFlow`：`null` 表示没改过，按首页顺序排满收起时的那几行；
改过就只认这个校区有的键、按首页顺序排，超了当前窗口的上限只取前面的（平板横屏上挑满的，转成竖屏照样截断，存的不动）；
写回时存当前实际生效的那份，顺手清掉已经没有的旧键（`ServicePinningTest` 覆盖）。
设置页的预览和首页用同一个列数和上限；开关时布局不动：格子数只跟屏幕走、不跟开关走（空位画成虚线格），
箭头和「恢复默认」的位置一直留着，列表也不重排，免得连着点几下点错行。

## 校内联系方式

数据是 `app/src/main/res/raw/campus_contacts.json`：16 个分区、386 条、399 个号码，逐条抄自各单位官网「联系我们」页，
每个分区带来源链接和来源页面自己标注的发布日期；一个分区的数据抄自多张页面时（科研院的五个处室页各有各的发布日期），
来源标在小节上（`ContactSection.sourceUrl` / `sourceDate`）而不是分区上。`docs/bnu-directory.html` 是检索时的原始整理稿。校内 5880 号段用手机拨必须
加区号，界面上一律显示完整的「010 5880 xxxx」。`CampusContactsTest` 校验分区数、条数与号码格式。

## 版本命名

版本名是 `<学年><学期>.<序号>`：`2627s1.01` 是 2026-2027 学年第一学期（秋季）的第 1 个版本，`2627s2.01` 是同一学年
第二学期（春季）的第 1 个版本。学年取起止两年的后两位，第二个年份总是起始年 +1；序号每学期从 01 重新数起。先后一律按
学年 → 学期 → 序号，春季学期因此排在同学年秋季之后。tag、APK 文件名、归档目录都用这个串（`v2627s1.01`）。
1.9.37 及更早是旧的数字版本，按第一段就已经更旧。

`versionCode` 由版本名推导（`学年 * 100000 + 学期 * 10000 + 序号`，`2627s1.01` → 262710001），发版只改
`app/build.gradle.kts` 里的 `versionName` 一处；格式写错直接让构建失败，`UpdateCheckerTest` 另外锁住本包的
版本名与 versionCode 的对应关系。**应用内比较版本名的 `UpdateChecker.parts` 必须与这套先后规则一致** ——
它取出版本名里所有数字串按顺序比，`2627s1.03` → [2627, 1, 3]；只取每段前导数字的写法会把 `s1`、`s2` 一起丢掉，
春季学期的更新就推送不出去。

## 应用内更新

`core/update/UpdateChecker.kt` 请求 GitHub 公开接口 `GET /repos/{owner}/{repo}/releases/latest`（仓库名来自
`BuildConfig.GITHUB_REPO`，fork 后在 `app/build.gradle.kts` 改一处即可），按上一节的规则比较版本号。下载交给系统
DownloadManager，文件落在应用私有外部目录，经 FileProvider 授权给系统安装器；系统安装时校验签名与已装版本一致。
应用在后台时下载完成改为发通知，回到设置页也能继续安装。

启动时的自动检查（`core/update/AutoUpdate.kt`，挂在界面根部的 `AutoUpdatePrompt`）：有网络、用户没关掉、进程内没查过、
距上次成功检查不少于 6 小时才发请求；查到的新版本若用户点过「以后再说」，同一版本不再弹，正在下载或已下载的版本也不再弹。
对话框与下载提示都注明安装包由 GitHub 提供、请注意网络环境。判断「有网络」只看 `NET_CAPABILITY_INTERNET`，不要求系统的联网校验通过。

## 混淆与崩溃栈

release 开启 R8 混淆、包层级打平与资源收缩，规则见 `app/proguard-rules.pro`。源文件名统一替换、只保留行号，
每次发版归档 `app/build/outputs/mapping/release/mapping.txt`，否则用户反馈的崩溃栈无法还原。
