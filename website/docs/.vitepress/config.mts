import { defineConfig } from 'vitepress'

const base = process.env.VITEPRESS_BASE || '/'

export default defineConfig({
  base,
  title: 'XrayFA',
  description: 'A simple Android proxy client built on Xray-core.',
  cleanUrls: true,
  lastUpdated: true,

  head: [
    ['link', { rel: 'icon', type: 'image/svg+xml', href: `${base}logo.svg` }],
    ['meta', { name: 'theme-color', content: '#3b5582' }],
    ['meta', { property: 'og:type', content: 'website' }],
    ['meta', { property: 'og:title', content: 'XrayFA — Simple Xray-core Client for Android' }],
    [
      'meta',
      {
        property: 'og:description',
        content: 'A lightweight Xray-core proxy client for Android with an intuitive interface and mainstream protocol support.'
      }
    ]
  ],

  themeConfig: {
    logo: '/logo.svg',
    siteTitle: 'XrayFA',
    search: {
      provider: 'local',
      options: {
        locales: {
          zh: {
            translations: {
              button: {
                buttonText: '搜索文档',
                buttonAriaLabel: '搜索文档'
              },
              modal: {
                noResultsText: '未找到相关结果',
                resetButtonTitle: '清除查询条件',
                footer: {
                  selectText: '选择',
                  navigateText: '切换',
                  closeText: '关闭'
                }
              }
            }
          },
          ru: {
            translations: {
              button: {
                buttonText: 'Поиск',
                buttonAriaLabel: 'Поиск'
              },
              modal: {
                noResultsText: 'Ничего не найдено',
                resetButtonTitle: 'Сбросить поиск',
                footer: {
                  selectText: 'выбрать',
                  navigateText: 'переход',
                  closeText: 'закрыть'
                }
              }
            }
          },
          ko: {
            translations: {
              button: {
                buttonText: '검색',
                buttonAriaLabel: '검색'
              },
              modal: {
                noResultsText: '검색 결과가 없습니다',
                resetButtonTitle: '검색어 지우기',
                footer: {
                  selectText: '선택',
                  navigateText: '이동',
                  closeText: '닫기'
                }
              }
            }
          }
        }
      }
    },
    socialLinks: [
      { icon: 'github', link: 'https://github.com/Q7DF1/XrayFA' }
    ]
  },

  locales: {
    root: {
      label: 'English',
      lang: 'en-US',
      themeConfig: {
        nav: [
          { text: 'Quick Start', link: '/guide/getting-started' },
          { text: 'Features', link: '/guide/features' },
          {
            text: 'Download',
            items: [
              { text: 'GitHub Releases', link: 'https://github.com/Q7DF1/XrayFA/releases' },
              { text: 'F-Droid', link: 'https://f-droid.org/packages/com.android.xrayfa/' }
            ]
          }
        ],
        sidebar: {
          '/guide/': [
            {
              text: 'User Guide',
              items: [
                { text: 'Download & Quick Start', link: '/guide/getting-started' },
                { text: 'Features & Protocols', link: '/guide/features' }
              ]
            }
          ]
        },
        editLink: {
          pattern: 'https://github.com/Q7DF1/XrayFA/edit/main/website/docs/:path',
          text: 'Edit this page on GitHub'
        },
        footer: {
          message: 'Powered by Xray-core.',
          copyright: 'XrayFA'
        }
      }
    },
    zh: {
      label: '简体中文',
      lang: 'zh-CN',
      title: 'XrayFA',
      description: '简单好用的 Android Xray-core 代理客户端，界面直观，支持主流协议与订阅管理。',
      themeConfig: {
        nav: [
          { text: '快速上手', link: '/zh/guide/getting-started' },
          { text: '功能与协议', link: '/zh/guide/features' },
          {
            text: '下载应用',
            items: [
              { text: 'GitHub Releases', link: 'https://github.com/Q7DF1/XrayFA/releases' },
              { text: 'F-Droid', link: 'https://f-droid.org/packages/com.android.xrayfa/' }
            ]
          }
        ],
        sidebar: {
          '/zh/guide/': [
            {
              text: '使用指南',
              items: [
                { text: '下载与快速上手', link: '/zh/guide/getting-started' },
                { text: '功能与支持协议', link: '/zh/guide/features' }
              ]
            }
          ]
        },
        outline: {
          label: '本页目录'
        },
        docFooter: {
          prev: '上一页',
          next: '下一页'
        },
        lastUpdated: {
          text: '最后更新于'
        },
        returnToTopLabel: '回到顶部',
        sidebarMenuLabel: '菜单',
        darkModeSwitchLabel: '主题切换',
        langMenuLabel: '切换语言',
        editLink: {
          pattern: 'https://github.com/Q7DF1/XrayFA/edit/main/website/docs/:path',
          text: '在 GitHub 上编辑此页'
        },
        footer: {
          message: '由 Xray-core 驱动',
          copyright: 'XrayFA'
        }
      }
    },
    ru: {
      label: 'Русский',
      lang: 'ru-RU',
      title: 'XrayFA',
      description: 'Простой и удобный клиент Xray-core для Android с понятным интерфейсом, поддержкой популярных протоколов и подписок.',
      themeConfig: {
        nav: [
          { text: 'Быстрый старт', link: '/ru/guide/getting-started' },
          { text: 'Возможности', link: '/ru/guide/features' },
          {
            text: 'Скачать',
            items: [
              { text: 'GitHub Releases', link: 'https://github.com/Q7DF1/XrayFA/releases' },
              { text: 'F-Droid', link: 'https://f-droid.org/packages/com.android.xrayfa/' }
            ]
          }
        ],
        sidebar: {
          '/ru/guide/': [
            {
              text: 'Руководство',
              items: [
                { text: 'Загрузка и быстрый старт', link: '/ru/guide/getting-started' },
                { text: 'Возможности и протоколы', link: '/ru/guide/features' }
              ]
            }
          ]
        },
        outline: {
          label: 'На этой странице'
        },
        docFooter: {
          prev: 'Предыдущая',
          next: 'Следующая'
        },
        lastUpdated: {
          text: 'Обновлено'
        },
        returnToTopLabel: 'Наверх',
        sidebarMenuLabel: 'Меню',
        darkModeSwitchLabel: 'Тема',
        langMenuLabel: 'Язык',
        editLink: {
          pattern: 'https://github.com/Q7DF1/XrayFA/edit/main/website/docs/:path',
          text: 'Редактировать на GitHub'
        },
        footer: {
          message: 'Работает на базе Xray-core',
          copyright: 'XrayFA'
        }
      }
    },
    ko: {
      label: '한국어',
      lang: 'ko-KR',
      title: 'XrayFA',
      description: '간단하고 쓰기 편한 Android용 Xray-core 프록시 클라이언트. 직관적인 인터페이스와 주요 프로토콜, 구독 관리를 지원합니다.',
      themeConfig: {
        nav: [
          { text: '빠른 시작', link: '/ko/guide/getting-started' },
          { text: '기능 및 프로토콜', link: '/ko/guide/features' },
          {
            text: '다운로드',
            items: [
              { text: 'GitHub Releases', link: 'https://github.com/Q7DF1/XrayFA/releases' },
              { text: 'F-Droid', link: 'https://f-droid.org/packages/com.android.xrayfa/' }
            ]
          }
        ],
        sidebar: {
          '/ko/guide/': [
            {
              text: '사용 가이드',
              items: [
                { text: '다운로드 및 빠른 시작', link: '/ko/guide/getting-started' },
                { text: '기능 및 지원 프로토콜', link: '/ko/guide/features' }
              ]
            }
          ]
        },
        outline: {
          label: '목차'
        },
        docFooter: {
          prev: '이전 페이지',
          next: '다음 페이지'
        },
        lastUpdated: {
          text: '마지막 업데이트'
        },
        returnToTopLabel: '맨 위로',
        sidebarMenuLabel: '메뉴',
        darkModeSwitchLabel: '테마 전환',
        langMenuLabel: '언어 변경',
        editLink: {
          pattern: 'https://github.com/Q7DF1/XrayFA/edit/main/website/docs/:path',
          text: 'GitHub에서 편집하기'
        },
        footer: {
          message: 'Xray-core 기반',
          copyright: 'XrayFA'
        }
      }
    }
  }
})
