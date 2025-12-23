# JSON试卷导入格式说明

## 文件格式
- 文件格式：JSON
- 编码：UTF-8
- 结构：JSON数组，包含多个试卷对象

## 试卷对象结构

### 顶层字段
```json
{
  "year": 2023,              // 必填：年份（整数）
  "type": "CET4",           // 必填：试卷类型，"CET4"或"CET6"
  "title": "试卷标题",       // 必填：试卷完整标题
  "listening": [...],        // 必填：听力题目数组
  "reading": [...],          // 必填：阅读题目数组
  "translation": {...},      // 可选：翻译题目对象（可为null）
  "writing": {...}          // 可选：写作题目对象（可为null）
}
```

## 题目对象结构（QuestionJson）

### 通用字段（所有题型）
```json
{
  "section": "Section A",           // 必填：所属部分
  "number": 1,                       // 必填：题目编号
  "content": "题目内容",             // 必填：题目内容/题干
  "correctAnswer": "A",              // 必填：正确答案
  "explanation": "解析内容",         // 可选：解析说明
  "score": 1                         // 可选：分值（默认0）
}
```

### 听力题目特有字段
```json
{
  "options": ["A. ...", "B. ..."],   // 必填：选项列表
  "audioPath": "/path/to/audio.mp3", // 可选：音频文件路径
  "audioStartTime": 0,               // 可选：音频开始时间（毫秒）
  "audioEndTime": 15000              // 可选：音频结束时间（毫秒）
}
```

### 阅读题目特有字段
```json
{
  "type": "WORD_FILLING",            // 可选：阅读题型
                                     // 可选值：WORD_FILLING, PARAGRAPH_MATCHING, READING_COMPREHENSION
  "options": ["A. ...", "B. ..."],  // 必填：选项列表（选择题）
  "passage": "文章内容..."           // 可选：文章内容
}
```

### 翻译题目特有字段
```json
{
  "referenceAnswer": "参考答案",      // 可选：参考答案
  "explanation": "翻译要点说明"      // 可选：翻译要点
}
```

### 写作题目特有字段
```json
{
  "referenceAnswer": "参考范文",      // 可选：参考范文
  "explanation": "写作要点说明"      // 可选：写作要点
}
```

## 题型说明

### 1. 听力（LISTENING）
- 必须有 `options` 字段
- 建议提供 `audioPath`、`audioStartTime`、`audioEndTime` 用于音频播放

### 2. 选词填空（WORD_FILLING）
- `type` 字段设为 `"WORD_FILLING"`
- 必须有 `options` 字段
- 建议提供 `passage` 字段

### 3. 段落匹配（PARAGRAPH_MATCHING）
- `type` 字段设为 `"PARAGRAPH_MATCHING"`
- 必须有 `options` 字段
- 建议提供 `passage` 字段

### 4. 阅读理解（READING_COMPREHENSION）
- `type` 字段设为 `"READING_COMPREHENSION"`
- 必须有 `options` 字段
- 建议提供 `passage` 字段

### 5. 翻译（TRANSLATION）
- 作为试卷的 `translation` 字段（单个对象，不是数组）
- 建议提供 `referenceAnswer` 和 `explanation`

### 6. 写作（WRITING）
- 作为试卷的 `writing` 字段（单个对象，不是数组）
- 建议提供 `referenceAnswer` 和 `explanation`

## 使用步骤

1. **准备JSON文件**
   - 按照上述格式创建JSON文件
   - 保存为 `.json` 格式

2. **导入试卷**
   - 打开APP，进入"我的" → "试卷练习"
   - 点击右上角菜单 → "导入JSON"
   - 选择准备好的JSON文件

3. **验证导入**
   - 导入成功后，在试卷列表中查看
   - 点击试卷进入详情页面，检查各部分题目

## 注意事项

1. **音频路径**：`audioPath` 必须是设备上可访问的文件路径
2. **时间单位**：`audioStartTime` 和 `audioEndTime` 单位为毫秒
3. **选项格式**：建议选项格式为 "A. 选项内容" 或 "B. 选项内容"
4. **编码问题**：确保JSON文件使用UTF-8编码，避免中文乱码
5. **数据验证**：导入前检查JSON格式是否正确，可以使用在线JSON验证工具

## 示例文件

项目根目录提供了 `exam_paper_example.json` 作为完整示例，包含：
- 四级试卷示例（2023年）
- 六级试卷示例（2022年）
- 各种题型的完整示例

