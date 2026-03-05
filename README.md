# Nexus 学习中枢（StudySystem）

> 把灵感、知识、复习、结构化思考，全部收拢到一个桌面工作台。
> **Nexus 不只是笔记工具，而是一套“输入 → 组织 → 输出 → 复习”的完整学习闭环。**

---

## 项目简介

Nexus 是一个基于 **JavaFX + Maven** 构建的个人知识管理系统，核心目标是：

- 快速记录（收件箱）
- 结构化整理（知识树 + 拖拽归档）
- 深度表达（Markdown 编辑与实时预览）
- 图形化思考（思维导图）
- 长期掌握（间隔复习）

如果你希望把“零散输入”真正沉淀为“可复用知识”，这个项目就是为你准备的。

---

## 核心功能

### 1) 知识树（TreeView）
- 支持节点新建、重命名、删除
- 支持层级组织知识结构
- 支持节点内容绑定 Markdown 文件

### 2) 收件箱（Inbox）
- 快速记录想法、摘录、临时笔记
- 支持从收件箱拖拽到知识树节点，自动归档
- 支持文本/内容追加到目标节点

### 3) Markdown 编辑器 + 实时预览
- 左侧编辑、右侧预览（可切换）
- 支持常见 Markdown 语法
- 支持图片插入与粘贴
- 支持快捷键与右键菜单编辑体验

### 4) 思维导图（Mind Map）
- 从知识节点打开对应思维导图
- 支持节点编辑、增删、结构调整
- 支持布局模板切换（Default / Tree / Fishbone / Tianpan）
- 支持保存同步回知识树
- 支持导出 **PNG** 与 **SVG**

### 5) 每日复习（Spaced Review）
- 基于节点复习间隔进行待复习筛选
- 支持“记得 / 忘记”反馈
- 自动更新复习间隔，形成长期记忆节奏

---

## 技术栈

- **Java 17**
- **JavaFX 21**（controls / fxml / web / swing）
- **Maven**
- **Jackson**（JSON 序列化）
- **CommonMark**（Markdown 渲染）
- **Ikonli FontAwesome5**（图标）

---

## 项目结构

```text
src/main/java/com/lycat/studysystem/
├── NexusApplication.java          # 应用入口
├── MainLayoutController.java      # 主界面控制器（核心逻辑）
├── model/
│   ├── KnowledgeNode.java         # 知识节点模型
│   └── InboxItem.java             # 收件箱项模型
├── service/
│   ├── FileManager.java           # 本地数据与文件读写
│   └── ReviewService.java         # 复习策略服务
└── ui/
    └── DragDropManager.java       # 拖拽管理

src/main/resources/
├── com/lycat/studysystem/MainLayout.fxml
├── css/dark-academic.css
└── data/                          # 运行时数据目录（nodes.json、markdown、images）
```

---

## 快速开始

### 1. 环境要求
- JDK 17+
- Maven 3.8+

### 2. 克隆并运行

```bash
git clone <your-repo-url>
cd StudySystem
mvn clean javafx:run
```

> 若你在 IDE 中运行，请直接启动：
> `com.lycat.studysystem.NexusApplication`

---

## 数据存储说明

项目默认将数据存储在：

- `src/main/resources/data/nodes.json`（知识树节点）
- `src/main/resources/data/*.md`（节点内容）
- `src/main/resources/data/images/`（图片资源）

建议你定期备份 `data` 目录，避免知识资产丢失。

---

## 适用场景

- 课程学习与知识体系搭建
- 面试题整理与回顾
- 读书笔记结构化沉淀
- 技术文档草稿 + 思维导图联动
- 个人知识库长期维护

---

## 开发方向（Roadmap）

- 更完整的思维导图操作工具栏
- 搜索与过滤能力增强
- 数据导入导出与版本备份
- 更先进的记忆算法（如 SM-2）
- 多主题与可视化美化

---

## 结语

学习从来不缺信息，缺的是把信息变成能力的系统。
**Nexus 的目标，就是帮你搭建这套系统。**

今天记录，明天连接，后天掌握。
把每一次输入都变成你的长期优势。
