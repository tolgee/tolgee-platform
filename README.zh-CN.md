<h1 align="center" style="border-bottom: none">
    <b>
        <a href="https://tolgee.io">Tolgee</a><br>
    </b>
    开发者爱用的开源本地化平台
    <br>
</h1>

<p align="center"><a href="README.md">English</a> | 简体中文</p>

<div align="center">


<h3 align="center">
  <a href="https://www.g2.com/products/tolgee/reviews" target="_blank" style="text-decoration: none;">
    🤫 喜欢 Tolgee 吗？请在 G2 上给我们评价 🙏
  </a>
</h3>

[![Logo](https://user-images.githubusercontent.com/18496315/188628892-33fcc282-26f1-4035-8105-95952bd93de9.svg)](https://tolgee.io)

Crowdin、Phrase、Lokalise 的开源替代方案

![example workflow](https://github.com/tolgee/tolgee-platform/actions/workflows/test.yml/badge.svg)
![kotlin](https://img.shields.io/github/languages/top/tolgee/tolgee-platform)
[![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=fff)](https://hub.docker.com/r/tolgee/tolgee)
[![github release](https://img.shields.io/github/v/release/tolgee/tolgee-platform?label=GitHub%20Release)](https://github.com/tolgee/tolgee-platform/releases/latest)
![licence](https://img.shields.io/badge/license-Apache%202%20%2F%20Tolgee%20EL-blue)
[![github stars](https://img.shields.io/github/stars/tolgee/tolgee-js?style=social&label=Tolgee%20JS)](https://github.com/tolgee/tolgee-js)
[![github stars](https://img.shields.io/github/stars/tolgee/tolgee-platform?style=social&label=Tolgee%20Platform)](https://github.com/tolgee/tolgee-platform)
[![Github discussions](https://img.shields.io/github/discussions/tolgee/tolgee-platform)](https://github.com/tolgee/tolgee-platform/discussions)
[![Dev.to](https://img.shields.io/badge/Dev.to-tolgee_i18n?logo=devdotto&logoColor=white)](https://dev.to/tolgee_i18n)
[![Read the Docs](https://img.shields.io/badge/Read%20the%20Docs-8CA1AF?logo=readthedocs&logoColor=fff)](https://docs.tolgee.io/)
[![Slack](https://img.shields.io/badge/Slack-4A154B?logo=slack&logoColor=fff)](https://join.slack.com/t/tolgeecommunity/shared_invite/zt-2zp55d175-_agXTfKKVbf1BYXlKlmwbA)
[![YouTube](https://img.shields.io/badge/YouTube-%23FF0000.svg?logo=YouTube&logoColor=white)](https://www.youtube.com/@tolgee)
[![LinkedIn](https://custom-icon-badges.demolab.com/badge/LinkedIn-0A66C2?logo=linkedin-white&logoColor=fff)](https://www.linkedin.com/company/tolgee/)
[![X](https://img.shields.io/badge/X-%23000000.svg?logo=X&logoColor=white)](https://x.com/Tolgee_i18n)
</div>

![Tolgee](tolgee.gif)

## 为什么使用 Tolgee？

它为你节省原本花在本地化任务上的宝贵时间，同时确保软件翻译无可挑剔。

![Frame 47](Tolgee-specs.gif)

### 上下文内翻译与一键截图

使用 Tolgee i18n 工具，轻松为代码添加翻译并直接在应用内编辑。只需按住 ALT/Option 键并点击某个元素，即可打开对话框轻松修改字符串——无需再翻找臃肿的 .json/.po 等文件。而且，上下文内翻译在生产环境中也能无缝工作。

只需一键，即可截取应用截图并高亮待翻译的短语。按住 ALT 并点击某个字符串，再点相机按钮——砰！截图瞬间生成。

![Tolgee in-context editing](tolgee-app.gif)

### 在生产环境中翻译

上下文内翻译在已部署应用的生产环境中也能无缝工作。借助 Tolgee Tools Chrome 插件，只需输入 API 密钥即可开始翻译——无需任何编程技能。任何人都能轻松为你的应用翻译做出贡献。

### 真正的集成

Tolgee 不只是一个把本地数据与后端同步的本地化平台。它通过强大的 SDK 无缝集成到你的应用中，提供真正嵌入式的翻译体验。

### 机器翻译

我们支持 **DeepL、Google Translate、AWS Translate 和 Azure Translator**——只需在设置中选择你偏好的服务。借助机器翻译，本地化流程大幅加速，译者可以利用 AI 建议实现更高效、更准确的翻译。

### AI 翻译

传统机器翻译一次只能看到一个字符串。AI 翻译则能看到它周围的情境：该短语在应用中的截图、键与项目描述、你的语言备注、翻译记忆中的匹配项，以及 Tolgee Context——SDK 从键在应用中的实际布局中收集的上下文。

结果是，有歧义的字符串不再靠猜。一个光秃秃的 "Open" 可以是按钮、状态或菜单项，AI 翻译会根据它出现的位置做出选择——并告诉你它采用了哪种理解，让审校者一眼就能判断是否同意。

你还可以通过描述项目与语言、或直接编辑翻译提示词来进一步塑造它。[了解更多](https://docs.tolgee.io/platform/translation_process/ai_translator)。

### 翻译记忆

Tolgee 会根据你在项目中此前使用过的译文自动给出建议，确保相似短语之间的一致性。  

翻译记忆建议包含**相似度百分比、键以及已译字符串的原文**，便于保持准确与连贯。

### 自动翻译

启用后，Tolgee 会使用**翻译记忆**或**机器翻译服务**即时翻译新键，确保字符串在创建时立即得到翻译。只需选择是否使用翻译记忆，并选定偏好的机器翻译服务，即可实现无缝自动化。

### 活动日志

轻松追踪谁修改、审校或评论了项目中的短语——一切清清楚楚。

### 评论翻译

如果觉得哪里不对，告诉其他人你想改什么。你可以直接在 Tolgee 平台内对任何翻译发表评论。

### 翻译历史

轻松追踪某个键在某种语言下具体译文的变更。如果出了问题，你确切知道该找谁！

## MCP Server

Tolgee 提供了一个 [MCP（Model Context Protocol）](https://modelcontextprotocol.io/) 服务器，让 AI 编程助手可以直接管理翻译——搜索键、创建与更新翻译、管理语言、触发机器翻译等等——全程无需离开编辑器。设置说明见 [DEVELOPMENT.md](DEVELOPMENT.md#mcp-server)。

## 文档

文档涵盖使用 Tolgee 的方方面面。部分亮点包括：

- [快速开始](https://docs.tolgee.io/)。注册、创建项目、跟着指南走，玩得开心！
- [JavaScript SDK](https://docs.tolgee.io/js-sdk)。试一试，并告诉我们你的想法 #FeedbackWanted ❤️
- [Tolgee CLI](https://docs.tolgee.io/tolgee-cli)。让使用 Tolgee 更轻松
- [集成](https://docs.tolgee.io/platform/integrations/about_integrations)。你说得出的，我们都有。
- [Junie 指南](.junie/guidelines.md)。面向新贡献者与初级开发者的指南。

## 快速开始 🚀

1. 在 [app.tolgee.io](https://app.tolgee.io/sign_up) 注册，或访问你自托管的实例
2. 创建一个项目
3. 按照项目集成部分的指南操作
4. 玩得开心！

![Integration guides](Tolgee-integration.gif)

## 报告 Bug

如需报告 Bug、提出改进建议或请求新功能，请提交一个 [issue](https://github.com/tolgee/tolgee-platform/issues)。

## 如何贡献

想参与贡献？太好了！你可以[立即开始](CONTRIBUTING.md)！

## 贡献者

<a href="https://github.com/tolgee/tolgee-platform/graphs/contributors">
  <img alt="contributors" src="https://contrib.rocks/image?repo=tolgee/tolgee-platform"/>
</a>

告诉我们你的想法！#FeedbackWanted ❤️
