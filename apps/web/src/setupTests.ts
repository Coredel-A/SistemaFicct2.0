import '@testing-library/jest-dom/vitest';

// jsdom no implementa los diálogos modales: basta con que se abran y se cierren.
HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
  this.open = true;
};
HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
  this.open = false;
};

// Cada prueba empieza en la raíz y sin filtros recordados de otra.
afterEach(() => {
  window.history.replaceState(null, '', '/');
  sessionStorage.clear();
});
