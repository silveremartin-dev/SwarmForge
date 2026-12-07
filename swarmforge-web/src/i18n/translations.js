// SwarmForge Web i18n Translation Dictionary
// Modular 5-Language Support with lazy dynamic locale loading (fr default eager; en/de/es/zh on demand)

import { fr } from './locales/fr.js'

export const DEFAULT_LANGUAGE = 'fr'

export const SUPPORTED_LANGUAGES = [
    { code: 'fr', name: 'Français', flag: '🇫🇷' },
    { code: 'en', name: 'English', flag: '🇬🇧' },
    { code: 'de', name: 'Deutsch', flag: '🇩🇪' },
    { code: 'es', name: 'Español', flag: '🇪🇸' },
    { code: 'zh', name: '中文 (Mandarin)', flag: '🇨🇳' }
]

const localeLoaders = {
    en: () => import('./locales/en.js').then(m => m.en),
    de: () => import('./locales/de.js').then(m => m.de),
    es: () => import('./locales/es.js').then(m => m.es),
    zh: () => import('./locales/zh.js').then(m => m.zh)
}

export const translations = { fr }

export async function loadLanguage(lang) {
    if (!lang || translations[lang]) return translations[lang] || fr
    const loader = localeLoaders[lang]
    if (!loader) return fr
    const dict = await loader()
    translations[lang] = dict
    return dict
}

export function getTranslation(lang, key, fallbackOrParams = '', params = null) {
    const activeLang = translations[lang] || translations[DEFAULT_LANGUAGE]
    let text = activeLang?.[key] ?? translations[DEFAULT_LANGUAGE]?.[key] ?? (typeof fallbackOrParams === 'string' ? fallbackOrParams : key)

    const actualParams = (typeof fallbackOrParams === 'object' && fallbackOrParams !== null) ? fallbackOrParams : params
    if (actualParams && typeof actualParams === 'object') {
        Object.entries(actualParams).forEach(([k, v]) => {
            text = text.replace(new RegExp(`\\{${k}\\}`, 'g'), v)
        })
    }
    return text
}
