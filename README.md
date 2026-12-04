<h1 align="center" style="border-bottom: none">
    <b>
        <a href="https://tolgee.io">Tolgee</a><br>
    </b>
    An open-source localization platform<br/> developers enjoy working with
    <br>
</h1>

<div align="center">


<h3 align="center">
  <a href="https://www.g2.com/products/tolgee/reviews" target="_blank" style="text-decoration: none;">
    🤫 Happy with Tolgee? Please review us on G2 🙏
  </a>
</h3>

[![Logo](https://user-images.githubusercontent.com/18496315/188628892-33fcc282-26f1-4035-8105-95952bd93de9.svg)](https://tolgee.io)

An open-source alternative to Crowdin, Phrase, or Lokalise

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

## Why use Tolgee?

It saves you valuable time that would otherwise be spent on localization tasks while ensuring your software is flawlessly translated.

![Frame 47](Tolgee-specs.gif)

### In context translating & One click screenshots

Easily add translations to your code and edit them directly within your app using the Tolgee i18n tool. Simply hold the ALT/Option key and click on an element to open a dialog where you can modify your strings effortlessly—no need to navigate through bulky .json/.po/.whatever files. Plus, in-context translation works seamlessly even in the production environment.

Just one click—that’s all it takes to capture a screenshot of your application with highlighted phrases for translation. Simply hold ALT + click on a string, then hit the camera button. Boom! Your screenshot is instantly generated.

![Tolgee in-context editing](tolgee-app.gif)

### Translating on production

In-context translation works seamlessly even in the production environment of your deployed app. With the Tolgee Tools Chrome plugin, simply enter your API key and start translating—no coding skills required. This makes it easy for anyone to contribute to your app’s translations effortlessly.

### True integrations

Tolgee isn't just another localization platform that simply syncs your local data with a backend. Instead, it seamlessly integrates into your app through powerful SDKs, providing a truly embedded translation experience.

### Machine translation

We support **DeepL, Google Translate, AWS Translate, and Azure Translator**—simply choose your preferred services in the settings. With machine translation, the localization process becomes significantly faster, allowing translators to leverage AI-powered suggestions for more efficient and accurate translations.

### AI translator

Conventional machine translation sees one string at a time. The AI translator sees the situation around it: screenshots of the phrase in your app, the key and project descriptions, your language notes, matches from the translation memory, and Tolgee Context, which the SDK gathers from how keys are actually laid out in your application.

The result is that ambiguous strings stop being a coin flip. A bare "Open" can be a button, a status or a menu item, and the AI translator picks based on where it appears—then tells you which reading it went with, so a reviewer can disagree at a glance.

You can shape it further by describing your project and languages, or by editing the translation prompt directly. [Read more](https://docs.tolgee.io/platform/translation_process/ai_translator).

### Translation memory

Tolgee automatically suggests translations based on those you've previously used in the project, ensuring consistency across similar phrases.  

Translation memory suggestions include the **similarity percentage, the key, and the original text** of the translated string, making it easy to maintain accuracy and coherence.

### Auto translation

When enabled, Tolgee instantly translates new keys using **translation memory** or **machine translation services**, ensuring your strings are translated immediately upon creation. Simply choose whether to use translation memory and select your preferred machine translation service for seamless automation.

### Activity log

Easily track who modified, reviewed, or commented on phrases in your project—all with complete clarity.

### Comment on translations

If something seems off, let others know what you'd change. You can leave comments on any translation directly within the Tolgee platform.

### Translation history

Easily track changes to specific translations of a particular key in a specific language. If something's amiss, you'll know exactly where to point the finger!

## MCP Server

Tolgee exposes an [MCP (Model Context Protocol)](https://modelcontextprotocol.io/) server that lets AI coding assistants manage translations directly — search keys, create and update translations, manage languages, trigger machine translation, and more — all without leaving your editor. See [DEVELOPMENT.md](DEVELOPMENT.md#mcp-server) for setup instructions.

## Documentation

The docs cover all aspects of using Tolgee. Some highlights include:

- [Get Started](https://docs.tolgee.io/). Sign up, Create a project, follow a guide, have fun!
- [JavaScript SDK](https://docs.tolgee.io/js-sdk). Play around and Let us know what you think #FeedbackWanted ❤️
- [Tolgee CLI](https://docs.tolgee.io/tolgee-cli). Make your life easier while using Tolgee
- [Integrations](https://docs.tolgee.io/platform/integrations/about_integrations). Name it and we have it.
- [Junie Guidelines](.junie/guidelines.md). Guidelines for new contributors and junior developers.

## Getting Started 🚀

1. Sign up at [app.tolgee.io](https://app.tolgee.io/sign_up) or access your self-hosted instance
2. Create a project
3. Follow a guide in the integration section of your project
4. Have fun!

![Integration guides](Tolgee-integration.gif)

To run a self-hosted Tolgee instance on your own server with [Appdonia](https://appdonia.com):

[![Deploy on Appdonia](https://appdonia.com/images/badges/deploy-on-appdonia.svg)](https://appdonia.com/self-host/tolgee)

## Report a Bug

For filing bugs, suggesting improvements, or requesting new features, please open an [issue](https://github.com/tolgee/tolgee-platform/issues).

## How to contribute

You wanna contribute? Great to hear that! You can start [right away](CONTRIBUTING.md)!

## Contributors

<a href="https://github.com/tolgee/tolgee-platform/graphs/contributors">
  <img alt="contributors" src="https://contrib.rocks/image?repo=tolgee/tolgee-platform"/>
</a>

Let us know what you think! #FeedbackWanted ❤️
