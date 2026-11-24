# StudyNote（NotePad 期中实验扩展版 v5.0）

StudyNote 是一款面向课堂记录与主动回忆的离线 Android 记事本应用。项目基于课程指定的 [Android NotePad 教师原始工程](https://github.com/fjnu-cse/NotePad)（[原版源码解析](https://blog.csdn.net/llfjfz/article/details/67638499)），采用 **Java + XML + SQLite + ContentProvider**，仅引入 `androidx.recyclerview` 一个轻量库实现双列瀑布流与滑动撤销，其余底部导航、底部弹出面板、6 套明暗主题、环形进度与统计图表均为原生自实现。

---

## 一、与教师初版 NotePad 功能对比（对照期中考核细则）

| 考核维度 | 教师初版 NotePad | StudyNote v5.0 实现亮点 |
| :--- | :--- | :--- |
| **基本功能 1：时间戳** | 列表仅显示标题，无时间展示 | 首页瀑布流卡片与编辑器页眉清晰展示分级时间（`今天 HH:mm` / `MM-dd HH:mm` / 跨年 `yyyy-MM-dd HH:mm`）；支持**置顶优先 + 按修改时间 / 创建时间 / 标题 / 卡片颜色**四维排序 |
| **基本功能 2：笔记搜索** | 无查询功能 | 标题 + 正文/待办项实时防抖联合查询（转义 `%`、`_`、`!` 通配符防止 SQL 误匹配），支持**关键词高亮着色**、命中条数提示、一键清空与独立无结果空态 |
| **扩展功能 1：UI 美化与主题偏好** | 早期 Android 默认黑白界面 | 内置 **3 套低饱和度多色主题**（鼠尾草·陶土 / 雾蓝·燕麦 / 墨灰·奶油），显式配对 **6 套明暗风格**（跟随系统 / 浅色 / 深色）与编辑器字号调节，支持应用内即时换肤 |
| **扩展功能 2：双列瀑布流与彩色便签** | 单列纯文本列表 | `RecyclerView` + `StaggeredGridLayoutManager` 双列便签墙，顶部课程色条 + **单篇 5 色柔和自定义底色**（浅/深色自适应）+ **延迟删库滑动撤销（5 秒 Undo）** |
| **扩展功能 3：课程分类管理** | 无分类 | 独立 `categories` 表实现课程增删改查（删课程笔记无损归入「未分类」），首页横向课程 Chip 条与搜索关键词组合筛选 |
| **扩展功能 4：独立待办清单** | 仅支持普通纯文本 | 新建可选「普通笔记」或「待办清单」；编辑页提供勾选自动沉底、删除线、回车连加与顶部进度条；首页卡片**直接可视化渲染勾选状态与完成进度条** |
| **扩展功能 5：间隔重复自测与学习统计**（核心创新） | 无复习功能 | 一键将笔记转为回忆题卡，内置 **5 阶段遗忘曲线**（1 / 3 / 7 / 14 / 30 天）、首页紧凑**三态复习栏**（环形进度 + 贴边进度条 + 连续打卡天数）、自测进度条与**学习统计 Tab**（掌握度 Lv0–Lv4 与课程分布） |
| **扩展功能 6：导出与整库备份恢复** | 无导出与备份 | 基于系统 SAF 文件选择器（无需额外存储权限），支持单篇导出 `.md` / `.txt` 与整库 `.json` 事务化备份恢复；空态与设置页提供「一键填充示例笔记」方便开箱体验 |

---

## 二、真机运行效果展示（Pixel 10 Pro · API 37）

### 1. 首页双列瀑布流、三态复习栏、搜索高亮与深色模式

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/01-home-waterfall.png" width="240" alt="首页双列瀑布流" /><br />
      <sub><b>首页双列瀑布流（鼠尾草·陶土）</b><br />时间戳 · 彩色卡片 · 待办进度条 · 三态复习栏</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/02-search-highlight.png" width="240" alt="搜索关键词高亮" /><br />
      <sub><b>标题+正文联合搜索与高亮</b><br />实时防抖 · 命中条数 · 关键词着色</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/07-home-dark-mist.png" width="240" alt="深色模式与雾蓝主题" /><br />
      <sub><b>雾蓝·燕麦 · 深色模式</b><br />6 套显式明暗主题 + 5 色深色卡片自适应</sub>
    </td>
  </tr>
</table>

### 2. 待办清单编辑、间隔重复自测、学习统计与偏好设置

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/screenshots/03-editor-checklist.png" width="190" alt="待办清单编辑器" /><br />
      <sub><b>待办清单编辑器</b><br />顶部进度条 · 勾选沉底 · 柔和底色</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/04-review-question.png" width="190" alt="间隔重复自测" /><br />
      <sub><b>间隔重复自测页</b><br />本轮进度条 · 揭晓答案 · 三档自评</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/05-stats-tab.png" width="190" alt="学习统计页" /><br />
      <sub><b>学习统计 Tab</b><br />连续打卡 · Lv0–Lv4 掌握度 · 课程分布</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/screenshots/06-settings-theme.png" width="190" alt="偏好设置与备份" /><br />
      <sub><b>偏好设置与备份</b><br />3 套色板 · 深浅色 · 字号 · JSON 备份</sub>
    </td>
  </tr>
</table>

---

## 三、核心技术实现说明

### 1. SQLite 数据库 v2 → v5 无损升级（`NotePadProvider.java`）

在完全保留原版 `notes` 表与对外 `ContentProvider` 契约的前提下，通过链式 `onUpgrade` 实现从教师原版 v2 到 v5 的无损平滑升级：

- **v3**：新增课程表 `categories` 及外键列 `notes.category_id`（`ON DELETE SET NULL`）。
- **v4**：新增复习计划表 `review_plans` 与复习日志表 `review_logs`（`UNIQUE(plan_id, round)` 防止重复打卡）。
- **v5**：新增 `pinned`（置顶）、`note_type`（0=普通笔记，1=待办清单）、`card_color`（0=默认，1~5=柔和底色），待办项以标准 Markdown `- [ ]` / `- [x]` 存储于 `note` 列，天然兼容全文检索与 Markdown 导出。

```java
@Override
public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    if (oldVersion < 3 && newVersion >= 3) addCourses(db);
    if (oldVersion < 4 && newVersion >= 4) addReviews(db);
    if (oldVersion < 5 && newVersion >= 5) addNoteVisualFields(db);
}

private void addNoteVisualFields(SQLiteDatabase db) {
    db.execSQL("ALTER TABLE notes ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0");
    db.execSQL("ALTER TABLE notes ADD COLUMN note_type INTEGER NOT NULL DEFAULT 0");
    db.execSQL("ALTER TABLE notes ADD COLUMN card_color INTEGER NOT NULL DEFAULT 0");
}
```

### 2. 标题与正文联合检索 + 通配符安全转义 + 关键词高亮（`StudyData.java` / `NotesAdapter.java`）

查询时对 `%`、`_`、`!` 进行转义并通过 `ESCAPE '!'` 匹配标题与正文，结合课程筛选与置顶优先四维排序；渲染卡片时用 `SpannableStringBuilder` 对命中子串进行大小写不敏感高亮着色：

```java
conditions.add("(title LIKE ? ESCAPE '!' OR note LIKE ? ESCAPE '!')");
String pattern = "%" + trimmed.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
// 排序子句（置顶始终优先，支持修改时间 / 创建时间 / 标题 / 卡片颜色）
return "pinned DESC, CASE WHEN card_color = 0 THEN 99 ELSE card_color END ASC, modified DESC, _id DESC";
```

### 3. 双列瀑布流与延迟删库滑动撤销（`NotesList.java` / `NotesAdapter.java`）

使用 `StaggeredGridLayoutManager(2, VERTICAL)` 与 `ItemTouchHelper` 实现左右滑动删除。为保证撤销后 `notes._id` 及外键关联的 `review_plans` / `review_logs` 100% 完整，采用**延迟物理删库策略**：滑动后先在 Adapter 中隐藏并展示 5 秒 Undo 条，仅在 5 秒到期或页面 `onStop()` 时才提交物理删除。

### 4. 五阶段间隔重复调度与事务原子性（`ReviewSchedule.java` / `NotePadProvider.java`）

五个阶段对应 `1 / 3 / 7 / 14 / 30` 天，困难重置至 Lv0，一般升 1 级，熟悉升 2 级（上限 Lv4）；提交评价在单个 SQLite 事务中原子更新 `review_plans` 并写入 `review_logs`，异常自动回滚。

### 5. 六套显式明暗主题与 SAF 整库 JSON 备份（`StudyTheme.java` / `BackupManager.java`）

未引入 `AppCompat`，通过自定义 `?attr/study*` 语义属性定义 6 套显式 Style（3 色板 × 明暗），在 `super.onCreate()` 前由 `StudyTheme.apply(this)` 动态应用。整库备份与恢复通过 Android Storage Access Framework（`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`）读写 JSON，零存储权限申请。

---

## 四、本地构建与自动化测试验收

- **开发环境**：Android Studio + Gradle 9.9.1 + AGP 9.5.1 + Android SDK 37 + Java（`minSdk 24` / `targetSdk 37`）
- **构建与静态检查**：
  ```powershell
  .\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
  ```
- **安装并运行全量 19 项自动化测试**（保留原版 16 项回归测试 + 新增 3 项 v5.0 专项测试）：
  ```powershell
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb shell am instrument -w com.example.android.notepad.tests/android.test.InstrumentationTestRunner
  ```
  验收输出：`OK (19 tests)`（详见 [docs/开发与测试记录.md](docs/开发与测试记录.md)）。
