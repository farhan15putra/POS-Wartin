<script setup>
defineProps({
  title: { type: String, required: true },
  message: { type: String, required: true },
  confirmLabel: { type: String, default: 'Ya, lanjutkan' },
  danger: { type: Boolean, default: true },
})
defineEmits(['confirm', 'cancel'])
</script>

<template>
  <div class="dt-sheet z-[70] sm:items-center sm:p-4" @click.self="$emit('cancel')">
    <section class="dt-sheet-panel px-3 pb-3 text-center sm:max-w-sm sm:rounded-2xl sm:p-6" role="dialog" aria-modal="true" aria-labelledby="confirm-title">
      <div class="dt-handle sm:hidden"></div>
      <span class="mx-auto mt-2 flex h-12 w-12 items-center justify-center rounded-full sm:mt-0" :class="danger ? 'bg-chili-soft text-chili sm:bg-error-container sm:text-on-error-container' : 'bg-leaf-soft text-leaf sm:bg-primary-fixed sm:text-on-primary-fixed'">
        <span class="material-symbols-outlined">{{ danger ? 'warning' : 'help' }}</span>
      </span>
      <h2 id="confirm-title" class="mt-3 font-display text-[19px] font-extrabold tracking-tight text-ink sm:text-headline-sm sm:text-primary">{{ title }}</h2>
      <p class="mt-1 text-[13px] text-muted sm:text-body-md sm:text-on-surface-variant">{{ message }}</p>
      <div class="dt-safe-bottom mt-5 flex flex-col gap-2 sm:flex-row-reverse sm:pb-0">
        <button type="button" class="flex min-h-[48px] flex-1 items-center justify-center rounded-xl px-4 text-[13px] font-bold sm:text-label-md sm:text-on-error" :class="danger ? 'bg-chili text-white sm:bg-error' : 'bg-leaf text-on-leaf sm:bg-secondary-container sm:text-on-secondary-fixed'" @click="$emit('confirm')">{{ confirmLabel }}</button>
        <button type="button" class="min-h-[48px] flex-1 rounded-xl border border-line px-4 text-[13px] font-semibold text-ink sm:border-surface-container-high sm:text-label-md sm:text-primary" @click="$emit('cancel')">Batal</button>
      </div>
    </section>
  </div>
</template>
