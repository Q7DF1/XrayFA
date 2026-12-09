<script setup lang="ts">
import { computed } from 'vue'
import { withBase } from 'vitepress'

const props = defineProps<{
  lang?: 'en' | 'zh'
}>()

const protocols = ['VLESS', 'VMess', 'Shadowsocks', 'Trojan', 'Hysteria2', 'SOCKS', 'HTTP']
const transports = ['RAW (TCP)', 'XHTTP', 'WebSocket', 'gRPC', 'HTTPUpgrade', 'KCP', 'XDRIVE']

const t = computed(() => {
  if (props.lang === 'zh') {
    return {
      eyebrow: 'FOR ANDROID · POWERED BY XRAY-CORE',
      heroTitleLine1: '简单好用的',
      heroTitleLine2: 'Xray-core 客户端',
      heroDesc:
        '面向 Android 的轻巧代理工具。界面直观，上手很快，支持主流协议与订阅管理。',
      primaryCta: '下载 Android 版',
      secondaryCta: '前往 F-Droid',
      guideCta: '使用指南',
      guideLink: withBase('/zh/guide/getting-started'),
      heroMeta: '支持 Android 9.0+ · 免费无广告 · 深色模式与大屏适配',
      bentoEyebrow: '化繁为简的每个细节',
      bentoTitle: '打开就会用，日常更省心',
      bentoSub: '每一屏只保留你真正需要的信息与操作，不必在层层菜单里反复寻找。',
      cards: [
        {
          id: 'home',
          tag: '一键连接',
          title: '状态与速度，一眼看清',
          desc: '离线连接地图、实时上传下载速率、当前配置与延迟，连上还是断开，点一下就够了。',
          img: withBase('/images/crops/home-clean.png'),
          alt: 'XrayFA 首页界面'
        },
        {
          id: 'config',
          tag: '配置管理',
          title: '配置再多，也不凌乱',
          desc: '按手动、全部、收藏与分组切换，常用配置标星置顶，测速与分享随手完成。',
          img: withBase('/images/crops/config-spotlight.png'),
          alt: 'XrayFA 配置管理界面'
        },
        {
          id: 'subscription',
          tag: '订阅与导入',
          title: '怎么导入都顺手',
          desc: '多份订阅集中管理、一键更新；也支持剪贴板粘贴、扫描二维码或导入完整 Xray JSON。',
          img: withBase('/images/crops/subscription-spotlight.png'),
          alt: 'XrayFA 订阅管理界面'
        },
        {
          id: 'settings',
          tag: '系统集成',
          title: '顺手的小开关，每天省一步',
          desc: '桌面可缩放连接小组件、状态栏实时通知、开机自启、分应用代理与局域网 SOCKS5 共享。',
          img: withBase('/images/crops/settings-spotlight.png'),
          alt: 'XrayFA 设置界面'
        }
      ],
      protoEyebrow: '简单但不简陋',
      protoTitle: '背后是完整的 Xray-core 能力',
      protoDesc: '日常使用保持克制与直觉，底层依然覆盖主流协议、新一代传输方式，以及自定义路由与 DNS。',
      protoLabel: '代理协议',
      transLabel: '网络传输',
      stepsEyebrow: '三步上手',
      stepsTitle: '一分钟开始使用',
      steps: [
        { num: '01', title: '安装应用', desc: '从 GitHub Releases（不确定架构选通用 APK）或 F-Droid 获取。' },
        { num: '02', title: '导入配置', desc: '粘贴分享链接、扫码、添加订阅或导入完整 Xray JSON。' },
        { num: '03', title: '点击连接', desc: '选中配置，回到首页点一下即可使用。' }
      ],
      dlTitle: '下载 XrayFA',
      dlDesc: '专为 Android 打造，免费无广告，开箱即用。',
      dlGithubTitle: 'GitHub Releases',
      dlGithubDesc: '第一时间获取最新版本，提供分架构与通用 APK',
      dlFdroidTitle: 'F-Droid',
      dlFdroidDesc: '独立构建分发，支持通过 F-Droid 客户端自动更新',
      dlFootNote: '两个渠道签名不同，切换渠道前请先备份配置。目前提供 Android 版本，iOS 尚未正式发布。'
    }
  }

  return {
    eyebrow: 'FOR ANDROID · POWERED BY XRAY-CORE',
    heroTitleLine1: 'A simple',
    heroTitleLine2: 'Xray-core client.',
    heroDesc:
      'A lightweight proxy client for Android with an intuitive interface, quick setup, and mainstream protocol support.',
    primaryCta: 'Download for Android',
    secondaryCta: 'Get on F-Droid',
    guideCta: 'User Guide',
    guideLink: withBase('/guide/getting-started'),
    heroMeta: 'Android 9.0+ · Free & Ad-Free · Dark Mode & Tablet Ready',
    bentoEyebrow: 'SIMPLE BY DESIGN',
    bentoTitle: 'Intuitive on day one. Effortless every day.',
    bentoSub: 'Every screen keeps only what matters right in front of you — no hunting through nested menus.',
    cards: [
      {
        id: 'home',
        tag: 'ONE TAP',
        title: 'Status and speed at a glance',
        desc: 'Offline connection map, live upload/download throughput, active profile, and latency — tap once to connect or disconnect.',
        img: withBase('/images/crops/home-clean.png'),
        alt: 'XrayFA Home screen'
      },
      {
        id: 'config',
        tag: 'PROFILES',
        title: 'Organized, even with dozens of profiles',
        desc: 'Switch cleanly between Manual, All, Favorite, and groups. Star go-to profiles and test or share in a tap.',
        img: withBase('/images/crops/config-spotlight.png'),
        alt: 'XrayFA Config screen'
      },
      {
        id: 'subscription',
        tag: 'IMPORT & SUBSCRIPTIONS',
        title: 'Every import flow, effortless',
        desc: 'Manage and refresh multiple subscriptions together, or import via clipboard, QR code, and full Xray JSON.',
        img: withBase('/images/crops/subscription-spotlight.png'),
        alt: 'XrayFA Subscription screen'
      },
      {
        id: 'settings',
        tag: 'ANDROID INTEGRATION',
        title: 'Thoughtful switches that save steps',
        desc: 'Resizable home-screen widget, live status notifications, boot auto-start, per-app routing, and LAN SOCKS5 sharing.',
        img: withBase('/images/crops/settings-spotlight.png'),
        alt: 'XrayFA Settings screen'
      }
    ],
    protoEyebrow: 'SIMPLE, NOT LIMITED',
    protoTitle: 'Full Xray-core power underneath',
    protoDesc: 'Minimal on the surface while covering mainstream protocols, modern transports, and custom routing & DNS.',
    protoLabel: 'Proxy Protocols',
    transLabel: 'Network Transports',
    stepsEyebrow: 'QUICK START',
    stepsTitle: 'Ready in under a minute',
    steps: [
      { num: '01', title: 'Install', desc: 'Get the universal APK from GitHub Releases or install via F-Droid.' },
      { num: '02', title: 'Import', desc: 'Paste links, scan a QR code, add a subscription, or load Xray JSON.' },
      { num: '03', title: 'Connect', desc: 'Pick a profile and tap once on Home to get started.' }
    ],
    dlTitle: 'Get XrayFA',
    dlDesc: 'Built for Android — simple, free, and ad-free.',
    dlGithubTitle: 'GitHub Releases',
    dlGithubDesc: 'Latest releases right away, split ABIs & universal APK',
    dlFdroidTitle: 'F-Droid',
    dlFdroidDesc: 'Independent builds with automatic updates via F-Droid',
    dlFootNote:
      'GitHub and F-Droid builds use different signing keys; back up your configs before switching channels. Android is available now; iOS is not yet released.'
  }
})
</script>

<template>
  <div class="xfa-landing">
    <!-- Hero -->
    <section class="xfa-hero">
      <div class="xfa-hero-inner">
        <div class="xfa-hero-copy">
          <div class="xfa-kicker">{{ t.eyebrow }}</div>

          <h1 class="xfa-hero-title">
            {{ t.heroTitleLine1 }}<br />
            <span class="xfa-accent-text">{{ t.heroTitleLine2 }}</span>
          </h1>

          <p class="xfa-hero-desc">{{ t.heroDesc }}</p>

          <div class="xfa-hero-actions">
            <a
              class="xfa-btn xfa-btn-primary"
              href="https://github.com/Q7DF1/XrayFA/releases"
              target="_blank"
              rel="noopener noreferrer"
            >
              <svg class="xfa-icon-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path stroke-linecap="round" stroke-linejoin="round" d="M12 3v12m0 0l-4-4m4 4l4-4M4 17v2a2 2 0 002 2h12a2 2 0 002-2v-2" />
              </svg>
              {{ t.primaryCta }}
            </a>
            <a
              class="xfa-btn xfa-btn-secondary"
              href="https://f-droid.org/packages/com.android.xrayfa/"
              target="_blank"
              rel="noopener noreferrer"
            >
              {{ t.secondaryCta }}
            </a>
            <a class="xfa-btn xfa-btn-link" :href="t.guideLink">
              {{ t.guideCta }} →
            </a>
          </div>

          <p class="xfa-hero-meta">{{ t.heroMeta }}</p>
        </div>

        <div class="xfa-hero-visual">
          <div class="xfa-hero-backdrop" />
          <div class="xfa-hero-screen">
            <img :src="withBase('/images/crops/home-clean.png')" alt="XrayFA Home screen" />
          </div>
        </div>
      </div>
    </section>

    <!-- Frameless UI Spotlight Bento Grid -->
    <section class="xfa-bento-section">
      <div class="xfa-section-head">
        <span class="xfa-eyebrow">{{ t.bentoEyebrow }}</span>
        <h2>{{ t.bentoTitle }}</h2>
        <p>{{ t.bentoSub }}</p>
      </div>

      <div class="xfa-showcase-grid">
        <article
          v-for="card in t.cards"
          :key="card.id"
          :class="['xfa-ui-card', `xfa-ui-card-${card.id}`]"
        >
          <div class="xfa-ui-card-head">
            <span class="xfa-card-tag">{{ card.tag }}</span>
            <h3>{{ card.title }}</h3>
            <p>{{ card.desc }}</p>
          </div>

          <div class="xfa-ui-stage">
            <div class="xfa-ui-sheet">
              <img :src="card.img" :alt="card.alt" loading="lazy" />
            </div>
          </div>
        </article>
      </div>
    </section>

    <!-- Protocol & Transport Capability -->
    <section class="xfa-proto-section">
      <div class="xfa-proto-panel">
        <div class="xfa-proto-intro">
          <span class="xfa-eyebrow">{{ t.protoEyebrow }}</span>
          <h2>{{ t.protoTitle }}</h2>
          <p>{{ t.protoDesc }}</p>
        </div>

        <div class="xfa-proto-lists">
          <div class="xfa-proto-group">
            <div class="xfa-proto-label">{{ t.protoLabel }}</div>
            <div class="xfa-chips">
              <span v-for="p in protocols" :key="p" class="xfa-chip xfa-chip-brand">{{ p }}</span>
            </div>
          </div>

          <div class="xfa-proto-group">
            <div class="xfa-proto-label">{{ t.transLabel }}</div>
            <div class="xfa-chips">
              <span v-for="tr in transports" :key="tr" class="xfa-chip">{{ tr }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- 3 Steps -->
    <section class="xfa-steps-section">
      <div class="xfa-section-head">
        <span class="xfa-eyebrow">{{ t.stepsEyebrow }}</span>
        <h2>{{ t.stepsTitle }}</h2>
      </div>

      <div class="xfa-steps-grid">
        <div v-for="step in t.steps" :key="step.num" class="xfa-step-card">
          <span class="xfa-step-num">{{ step.num }}</span>
          <h3>{{ step.title }}</h3>
          <p>{{ step.desc }}</p>
        </div>
      </div>
    </section>

    <!-- Download -->
    <section class="xfa-download-section">
      <div class="xfa-download-box">
        <h2>{{ t.dlTitle }}</h2>
        <p class="xfa-download-sub">{{ t.dlDesc }}</p>

        <div class="xfa-channel-grid">
          <a
            class="xfa-channel-card xfa-channel-primary"
            href="https://github.com/Q7DF1/XrayFA/releases"
            target="_blank"
            rel="noopener noreferrer"
          >
            <div class="xfa-channel-top">
              <span class="xfa-channel-name">{{ t.dlGithubTitle }}</span>
              <span class="xfa-arrow">↗</span>
            </div>
            <p>{{ t.dlGithubDesc }}</p>
          </a>

          <a
            class="xfa-channel-card"
            href="https://f-droid.org/packages/com.android.xrayfa/"
            target="_blank"
            rel="noopener noreferrer"
          >
            <div class="xfa-channel-top">
              <span class="xfa-channel-name">{{ t.dlFdroidTitle }}</span>
              <span class="xfa-arrow">↗</span>
            </div>
            <p>{{ t.dlFdroidDesc }}</p>
          </a>
        </div>

        <p class="xfa-download-note">{{ t.dlFootNote }}</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.xfa-landing {
  color: var(--vp-c-text-1);
  overflow-x: clip;
}

/* Hero */
.xfa-hero {
  padding: 56px 24px 80px;
}

.xfa-hero-inner {
  max-width: 1120px;
  margin: 0 auto;
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  align-items: center;
  gap: 56px;
}

.xfa-kicker {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.14em;
  color: var(--vp-c-text-3);
  margin-bottom: 18px;
}

.xfa-hero-title {
  margin: 0 0 22px;
  font-size: clamp(36px, 4.6vw, 56px);
  font-weight: 800;
  line-height: 1.15;
  letter-spacing: -0.035em;
}

.xfa-accent-text {
  color: var(--vp-c-brand-1);
}

.xfa-hero-desc {
  margin: 0 0 32px;
  font-size: 17px;
  line-height: 1.75;
  color: var(--vp-c-text-2);
  max-width: 500px;
}

.xfa-hero-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}

.xfa-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 12px 24px;
  border-radius: 999px;
  font-size: 15px;
  font-weight: 600;
  text-decoration: none;
  transition: transform 0.16s ease, box-shadow 0.2s ease, background-color 0.2s ease, border-color 0.2s ease;
}

.xfa-btn:hover {
  transform: translateY(-1px);
}

.xfa-btn-primary {
  background: var(--vp-c-brand-1);
  color: #ffffff;
  box-shadow: 0 10px 24px rgba(59, 85, 130, 0.22);
}

.dark .xfa-btn-primary {
  color: #0e1420;
}

.xfa-btn-primary:hover {
  background: var(--vp-c-brand-2);
}

.xfa-btn-secondary {
  background: var(--xfa-card-bg);
  color: var(--vp-c-text-1);
  border: 1px solid var(--xfa-surface-border);
}

.xfa-btn-secondary:hover {
  border-color: var(--vp-c-brand-1);
  color: var(--vp-c-brand-1);
}

.xfa-btn-link {
  padding: 12px 12px;
  color: var(--vp-c-text-2);
}

.xfa-btn-link:hover {
  color: var(--vp-c-brand-1);
}

.xfa-icon-sm {
  width: 17px;
  height: 17px;
}

.xfa-hero-meta {
  margin: 22px 0 0;
  font-size: 13px;
  color: var(--vp-c-text-3);
}

/* Frameless Floating Hero Screen */
.xfa-hero-visual {
  position: relative;
  display: flex;
  justify-content: center;
  align-items: center;
}

.xfa-hero-backdrop {
  position: absolute;
  width: 340px;
  height: 340px;
  border-radius: 50%;
  background: radial-gradient(
    circle,
    rgba(59, 85, 130, 0.16) 0%,
    rgba(100, 145, 200, 0.08) 55%,
    transparent 100%
  );
  filter: blur(36px);
  pointer-events: none;
}

.xfa-hero-screen {
  position: relative;
  z-index: 1;
  width: 280px;
  border-radius: 30px;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid rgba(25, 42, 70, 0.09);
  box-shadow: var(--xfa-screen-shadow);
}

.xfa-hero-screen img {
  width: 100%;
  height: auto;
  display: block;
}

/* Shared Section Header */
.xfa-bento-section,
.xfa-proto-section,
.xfa-steps-section,
.xfa-download-section {
  max-width: 1120px;
  margin: 0 auto;
  padding: 0 24px 88px;
}

.xfa-section-head {
  text-align: center;
  max-width: 620px;
  margin: 0 auto 44px;
}

.xfa-eyebrow {
  display: inline-block;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: var(--vp-c-brand-1);
  margin-bottom: 10px;
}

.xfa-section-head h2 {
  margin: 0 0 12px;
  font-size: clamp(26px, 3vw, 36px);
  font-weight: 800;
  line-height: 1.22;
  letter-spacing: -0.025em;
}

.xfa-section-head p {
  margin: 0;
  font-size: 16px;
  line-height: 1.65;
  color: var(--vp-c-text-2);
}

/* Apple/Material-inspired Frameless UI Showcase Grid */
.xfa-showcase-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;
}

.xfa-ui-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  border-radius: 28px;
  background: var(--xfa-surface);
  border: 1px solid var(--xfa-surface-border);
  overflow: hidden;
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.xfa-ui-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--xfa-card-shadow);
}

.xfa-ui-card-head {
  padding: 32px 32px 24px;
}

.xfa-card-tag {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--vp-c-brand-1);
  background: var(--vp-c-brand-soft);
  padding: 4px 10px;
  border-radius: 999px;
  margin-bottom: 12px;
}

.xfa-ui-card-head h3 {
  margin: 0 0 10px;
  font-size: 22px;
  font-weight: 750;
  line-height: 1.3;
  letter-spacing: -0.02em;
}

.xfa-ui-card-head p {
  margin: 0;
  font-size: 15px;
  line-height: 1.65;
  color: var(--vp-c-text-2);
}

.xfa-ui-stage {
  position: relative;
  padding: 8px 36px 0;
  height: 360px;
  overflow: hidden;
  display: flex;
  justify-content: center;
  align-items: flex-start;
}

.xfa-ui-stage::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 68px;
  background: linear-gradient(to bottom, transparent, var(--xfa-surface));
  pointer-events: none;
}

.xfa-ui-sheet {
  width: 100%;
  max-width: 340px;
  border-radius: 22px 22px 0 0;
  overflow: hidden;
  background: #ffffff;
  border: 1px solid rgba(25, 42, 70, 0.08);
  border-bottom: none;
  box-shadow: 0 14px 36px rgba(22, 38, 66, 0.1);
}

.xfa-ui-sheet img {
  width: 100%;
  height: auto;
  display: block;
}

/* Protocol Panel */
.xfa-proto-panel {
  display: grid;
  grid-template-columns: minmax(0, 0.95fr) minmax(0, 1.05fr);
  gap: 40px;
  align-items: center;
  padding: 40px;
  border-radius: 28px;
  background: var(--xfa-card-bg);
  border: 1px solid var(--xfa-surface-border);
  box-shadow: var(--xfa-card-shadow);
}

.xfa-proto-intro h2 {
  margin: 0 0 12px;
  font-size: clamp(22px, 2.5vw, 30px);
  font-weight: 800;
  line-height: 1.25;
  letter-spacing: -0.02em;
}

.xfa-proto-intro p {
  margin: 0;
  font-size: 15px;
  line-height: 1.7;
  color: var(--vp-c-text-2);
}

.xfa-proto-lists {
  display: flex;
  flex-direction: column;
  gap: 22px;
}

.xfa-proto-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--vp-c-text-3);
  margin-bottom: 10px;
}

.xfa-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.xfa-chip {
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 600;
  background: var(--xfa-surface);
  border: 1px solid var(--xfa-surface-border);
  color: var(--vp-c-text-1);
}

.xfa-chip-brand {
  background: var(--vp-c-brand-soft);
  border-color: transparent;
  color: var(--vp-c-brand-1);
}

/* Steps */
.xfa-steps-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.xfa-step-card {
  background: var(--xfa-surface);
  border: 1px solid var(--xfa-surface-border);
  border-radius: 22px;
  padding: 28px;
}

.xfa-step-num {
  display: inline-block;
  font-size: 12px;
  font-weight: 800;
  color: var(--vp-c-brand-1);
  background: var(--vp-c-brand-soft);
  padding: 4px 10px;
  border-radius: 999px;
  margin-bottom: 14px;
}

.xfa-step-card h3 {
  margin: 0 0 8px;
  font-size: 18px;
  font-weight: 700;
}

.xfa-step-card p {
  margin: 0;
  font-size: 14px;
  line-height: 1.65;
  color: var(--vp-c-text-2);
}

/* Download */
.xfa-download-box {
  border-radius: 28px;
  padding: 48px 36px;
  text-align: center;
  background: var(--xfa-surface);
  border: 1px solid var(--xfa-surface-border);
}

.xfa-download-box h2 {
  margin: 0 0 10px;
  font-size: clamp(26px, 3vw, 34px);
  font-weight: 800;
  letter-spacing: -0.02em;
}

.xfa-download-sub {
  max-width: 520px;
  margin: 0 auto 28px;
  font-size: 16px;
  line-height: 1.65;
  color: var(--vp-c-text-2);
}

.xfa-channel-grid {
  max-width: 680px;
  margin: 0 auto 22px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  text-align: left;
}

.xfa-channel-card {
  display: block;
  padding: 22px 24px;
  border-radius: 20px;
  background: var(--xfa-card-bg);
  border: 1px solid var(--xfa-surface-border);
  text-decoration: none;
  transition: transform 0.16s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

.xfa-channel-card:hover {
  transform: translateY(-2px);
  border-color: var(--vp-c-brand-1);
  box-shadow: var(--xfa-card-shadow);
}

.xfa-channel-primary {
  border-color: rgba(59, 85, 130, 0.32);
}

.xfa-channel-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.xfa-channel-name {
  font-size: 16px;
  font-weight: 700;
  color: var(--vp-c-text-1);
}

.xfa-arrow {
  font-size: 16px;
  font-weight: 700;
  color: var(--vp-c-brand-1);
}

.xfa-channel-card p {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: var(--vp-c-text-2);
}

.xfa-download-note {
  margin: 0;
  font-size: 13px;
  color: var(--vp-c-text-3);
}

/* Responsive */
@media (max-width: 960px) {
  .xfa-hero-inner,
  .xfa-showcase-grid,
  .xfa-proto-panel {
    grid-template-columns: 1fr;
    gap: 32px;
  }

  .xfa-hero-copy {
    text-align: center;
  }

  .xfa-hero-desc {
    margin-left: auto;
    margin-right: auto;
  }

  .xfa-hero-actions {
    justify-content: center;
  }

  .xfa-steps-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .xfa-hero {
    padding: 36px 18px 56px;
  }

  .xfa-hero-screen {
    width: 248px;
  }

  .xfa-ui-card-head {
    padding: 24px 22px 18px;
  }

  .xfa-ui-stage {
    padding: 8px 20px 0;
    height: 310px;
  }

  .xfa-proto-panel {
    padding: 28px 22px;
  }

  .xfa-channel-grid {
    grid-template-columns: 1fr;
  }

  .xfa-download-box {
    padding: 34px 20px;
  }
}
</style>
