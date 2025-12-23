# 2023.12六级真题JSON结构分析

## 当前JSON结构

### 层级结构设计（避免冗余）

#### 1. 写作部分
```json
"writing": {
  "section": "Part I",
  "number": 1,
  "content": "题目要求...",
  "referenceAnswer": "",
  "explanation": "",
  "score": 15
}
```
- ✅ 独立题目，无冗余

#### 2. 听力部分（层级结构）
```json
"listening": {
  "sectionA": {
    "conversations": [
      {
        "id": "conv1",
        "audioPath": "...",
        "audioStartTime": 0,
        "audioEndTime": 0,
        "questions": [
          {"number": 1, "options": [...], ...},
          {"number": 2, "options": [...], ...}
        ]
      }
    ]
  }
}
```
- ✅ 对话内容只存储一次（通过audioPath）
- ✅ 多个题目共享同一个对话音频
- ✅ 避免了重复存储对话内容

#### 3. 阅读部分

**Section A - 选词填空：**
```json
"sectionA": {
  "passage": "完整文章内容...",
  "wordBank": ["A) apt", "B) burning", ...],
  "blanks": [
    {"number": 26, "correctAnswer": "", ...},
    {"number": 27, "correctAnswer": "", ...}
  ]
}
```
- ✅ 文章只存储一次
- ✅ 10个空白题共享同一篇文章
- ✅ 避免了重复存储文章

**Section B - 段落匹配：**
```json
"sectionB": {
  "passage": "完整文章内容...",
  "paragraphs": [
    {"letter": "A", "content": "..."},
    {"letter": "B", "content": "..."}
  ],
  "statements": [
    {"number": 36, "content": "...", "correctAnswer": ""},
    {"number": 37, "content": "...", "correctAnswer": ""}
  ]
}
```
- ✅ 文章只存储一次
- ✅ 10个匹配题共享同一篇文章
- ✅ 避免了重复存储文章

**Section C - 仔细阅读：**
```json
"sectionC": {
  "passages": [
    {
      "id": "passage1",
      "passage": "文章1完整内容...",
      "questions": [
        {"number": 46, "options": [...], ...},
        {"number": 47, "options": [...], ...}
      ]
    },
    {
      "id": "passage2",
      "passage": "文章2完整内容...",
      "questions": [...]
    }
  ]
}
```
- ✅ 每篇文章只存储一次
- ✅ 每篇文章的多个题目共享该文章
- ✅ 避免了重复存储文章

#### 4. 翻译部分
```json
"translation": {
  "section": "Part IV",
  "content": "翻译题目...",
  "referenceAnswer": "",
  "score": 15
}
```
- ✅ 独立题目，无冗余

## 数据库结构调整建议

### 当前数据库结构问题
当前数据库设计中，每个Question都独立存储，导致：
- 同一篇文章/对话被重复存储多次
- 数据冗余严重
- 存储空间浪费

### 建议的新数据库结构

#### 1. 新增表：Passage/Conversation表
```sql
-- 文章/对话内容表
CREATE TABLE passages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    paper_id INTEGER,
    type TEXT,  -- 'LISTENING_CONVERSATION', 'LISTENING_PASSAGE', 'LISTENING_RECORDING', 'READING_PASSAGE'
    section TEXT,  -- 'Section A', 'Section B', etc.
    title TEXT,
    content TEXT,  -- 文章/对话内容（文本或音频路径）
    audio_path TEXT,
    audio_start_time INTEGER,
    audio_end_time INTEGER,
    word_bank TEXT,  -- JSON格式，用于选词填空
    paragraphs TEXT,  -- JSON格式，用于段落匹配
    FOREIGN KEY(paper_id) REFERENCES exam_papers(id) ON DELETE CASCADE
);
```

#### 2. 修改Question表
```sql
-- 题目表（不再存储passage字段）
CREATE TABLE questions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    paper_id INTEGER,
    passage_id INTEGER,  -- 新增：关联到passage/conversation
    type TEXT,
    section TEXT,
    number INTEGER,
    content TEXT,
    options TEXT,  -- JSON格式
    correct_answer TEXT,
    explanation TEXT,
    score INTEGER,
    FOREIGN KEY(paper_id) REFERENCES exam_papers(id) ON DELETE CASCADE,
    FOREIGN KEY(passage_id) REFERENCES passages(id) ON DELETE CASCADE
);
```

### 数据关系
```
exam_papers (试卷)
    │
    ├── passages (文章/对话) [1:N]
    │       │
    │       └── questions (题目) [1:N]
    │
    ├── questions (独立题目，如写作、翻译) [1:N]
    │
    └── study_progress (学习进度) [1:1]
```

### 优势
1. **消除冗余**：文章/对话内容只存储一次
2. **节省空间**：大幅减少存储空间
3. **易于维护**：修改文章内容只需更新一处
4. **查询效率**：可以通过passage_id快速获取相关题目

## 下一步
1. ✅ JSON结构已确认（层级结构，避免冗余）
2. ⏳ 等待用户确认JSON结构
3. ⏳ 根据确认的JSON结构调整数据库设计
4. ⏳ 更新导入工具以支持新结构
5. ⏳ 更新UI代码以适配新结构

