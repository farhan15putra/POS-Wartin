import { ref } from 'vue'

// theme.js in public/ sets data-theme before Vue mounts, so this only mirrors it.
export const theme = ref(document.documentElement.dataset.theme || 'light')

export function toggleTheme() {
  theme.value = theme.value === 'dark' ? 'light' : 'dark'
  document.documentElement.dataset.theme = theme.value
  try {
    localStorage.setItem('wartin-theme', theme.value)
  } catch {
    /* storage penuh / mode privat */
  }
}
