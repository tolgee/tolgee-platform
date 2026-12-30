[English](README.md) | 简体中文

<h1 align="center" style="border-bottom: none">
    <b>
        <a href="https://tolgee.io">Tolgee</a><br>
    </b>
    一款开发者乐于使用的<br/>开源本地化平台
    <br>
</h1>

<div align="center">


<h3 align="center">
  <a href="https://www.g2.com/products/tolgee/reviews" target="_blank" style="text-decoration: none;">
    🤫 喜欢 Tolgee 吗？欢迎在 G2 上为我们留下一条评价 🙏
  </a>
</h3>

[![Logo](https://user-images.githubusercontent.com/18496315/188628892-33fcc282-26f1-4035-8105-95952bd93de9.svg)](https://tolgee.io)

Crowdin、Phrase 或 Lokalise 的开源替代方案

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

它能为你省下原本耗在本地化工作上的宝贵时间，同时确保软件的翻译无可挑剔。

![Frame 47](Tolgee-specs.gif)

### 上下文内翻译与一键截图

借助 Tolgee i18n 工具，你可以轻松为代码添加译文，并直接在应用内编辑。只需按住 ALT/Option 键并点击某个元素，即可打开对话框，轻松修改文案——再也不必翻找臃肿的 .json/.po 等各类文件。而且，即使在生产环境中，上下文内翻译也能流畅运行。

只需一键，就能截取应用截图，并高亮标出待翻译的文案。按住 ALT 并点击某段文案，再点一下相机按钮——砰！截图瞬间生成。

![Tolgee in-context editing](tolgee-app.gif)

### 在生产环境中翻译

即使在已部署应用的生产环境中，上下文内翻译也能流畅运行。借助 Tolgee Tools Chrome 插件，只需填入你的 API 密钥即可开始翻译，无需任何编程技能。这样一来，任何人都能轻松参与应用的翻译工作。

### 真正的集成

Tolgee 不只是又一个把本地数据同步到后端的本地化平台。它通过功能强大的 SDK 无缝融入你的应用，带来真正内嵌式的翻译体验。

### 机器翻译

我们支持 **DeepL、Google Translate、AWS Translate 和 Azure Translator**——只需在设置中选择你偏好的服务即可。有了机器翻译，本地化流程会快得多，译者可以借助 AI 驱动的建议，译得更高效、更准确。

### AI 翻译器

传统的机器翻译一次只能看到一条文案。而 AI 翻译器能看到文案所处的整体语境：该文案在应用中的截图、键名与项目说明、你的语言备注、翻译记忆中的匹配结果，以及 SDK 根据各键名在应用中的实际布局收集的 Tolgee Context。

这样一来，含义模糊的文案不再靠猜。一个孤零零的 “Open” 可能是按钮、状态，也可能是菜单项；AI 翻译器会根据它出现的位置作出判断，并告诉你它采用的是哪一种理解，审校者一眼就能看出是否认同。

你还可以通过描述项目与语言，或直接编辑翻译提示词，进一步塑造它的表现。[了解更多](https://docs.tolgee.io/platform/translation_process/ai_translator)。

### 翻译记忆

Tolgee 会根据你在项目中以往用过的译文自动给出建议，确保相似文案的译法保持一致。  

翻译记忆建议包含待译文案的**相似度百分比、键名和原文**，便于你兼顾准确性与一致性。

### 自动翻译

启用后，Tolgee 会利用**翻译记忆**或**机器翻译服务**即时翻译新建的键名，确保文案一经创建便立即完成翻译。你只需选择是否使用翻译记忆，并挑选偏好的机器翻译服务，即可实现无缝自动化。

### 活动日志

轻松追踪项目中谁修改、审校或评论过哪些文案——一切一目了然。

### 评论译文

如果觉得哪里不对，就告诉其他人你想怎么改。你可以直接在 Tolgee 平台内对任意译文发表评论。

### 翻译历史

轻松追踪某个键名在特定语言下各条译文的变更。如果出了问题，你能确切知道该找谁！

## MCP 服务器

Tolgee 提供了一个 [MCP（Model Context Protocol，模型上下文协议）](https://modelcontextprotocol.io/) 服务器，让 AI 编程助手可以直接管理译文——搜索键名、创建和更新译文、管理语言、触发机器翻译等等——全程无需离开编辑器。设置方法见 [DEVELOPMENT.md](DEVELOPMENT.md#mcp-server)。

## 文档

文档涵盖了使用 Tolgee 的方方面面。其中几个亮点包括：

- [快速上手](https://docs.tolgee.io/)。注册账号、创建项目、跟着指南走，玩得开心！
- [JavaScript SDK](https://docs.tolgee.io/js-sdk)。上手试试，并告诉我们你的想法 #FeedbackWanted ❤️
- [Tolgee CLI](https://docs.tolgee.io/tolgee-cli)。让使用 Tolgee 的生活更轻松
- [集成](https://docs.tolgee.io/platform/integrations/about_integrations)。你能想到的，我们都有。
- [Junie 指南](.junie/guidelines.md)。面向新贡献者与初级开发者的指南。

## 快速开始 🚀

1. 在 [app.tolgee.io](https://app.tolgee.io/sign_up) 注册，或访问你自托管的实例
2. 创建一个项目
3. 按照项目集成部分的指南操作
4. 玩得开心！

![Integration guides](Tolgee-integration.gif)

## 报告 Bug

如需提交 Bug、提出改进建议或请求新功能，请新建一个 [issue](https://github.com/tolgee/tolgee-platform/issues)。

## 如何参与贡献

想参与贡献？太好了！你可以[马上开始](CONTRIBUTING.md)！

## 贡献者

<a href="https://github.com/tolgee/tolgee-platform/graphs/contributors">
  <img alt="contributors" src="https://contrib.rocks/image?repo=tolgee/tolgee-platform"/>
</a>

告诉我们你的想法！#FeedbackWanted ❤️
