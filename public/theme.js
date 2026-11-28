(function () {
  var saved = null
  try {
    saved = localStorage.getItem('wartin-theme')
  } catch (e) {
    saved = null
  }
  var dark = saved === 'dark' || (!saved && window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
})()
