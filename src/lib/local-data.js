const KEY = 'wartin-pos-data'

export function readLocalData() {
  try {
    const data = JSON.parse(localStorage.getItem(KEY) || '{}')
    return data && typeof data === 'object' && !Array.isArray(data) ? data : {}
  } catch { return {} }
}

export function saveLocalData(patch) {
  const data = { ...readLocalData(), ...patch }
  localStorage.setItem(KEY, JSON.stringify(data))
  return data
}
