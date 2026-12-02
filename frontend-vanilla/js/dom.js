// Kleine DOM-Helfer.
//
// Sicherheit: Daten aus der API werden NIE per innerHTML eingefügt, sondern immer als
// textContent. Ein Firmenname wie '<img src=x onerror=alert(1)>' bleibt so harmloser Text
// (Schutz vor Cross-Site-Scripting, XSS).

/**
 * Erzeugt ein Element. el('td', { className: 'muted' }, 'Text', anderesElement)
 * Strings als Kinder werden zu Textknoten, also nie als HTML interpretiert.
 */
export function el(tag, props = {}, ...children) {
  const element = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (key === 'dataset') {
      Object.assign(element.dataset, value);
    } else if (key.startsWith('on') && typeof value === 'function') {
      element.addEventListener(key.slice(2).toLowerCase(), value);
    } else if (value !== undefined && value !== null && value !== false) {
      element[key] = value;
    }
  }
  for (const child of children.flat()) {
    if (child !== null && child !== undefined && child !== false) {
      element.append(child instanceof Node ? child : document.createTextNode(String(child)));
    }
  }
  return element;
}

/** Füllt ein <select> mit Optionen; die erste vorhandene Option (z. B. "Alle") bleibt. */
export function fillSelect(select, items, { keepFirst = true } = {}) {
  const first = keepFirst ? select.options[0] : null;
  select.replaceChildren(...(first ? [first] : []));
  for (const { value, label } of items) {
    select.append(el('option', { value: String(value) }, label));
  }
}

// ---------- Lade-, Fehler- und Leerzustand ----------

export function showLoading(stateBox, text = 'Wird geladen …') {
  stateBox.replaceChildren(el('div', { className: 'loading' }, el('span', { className: 'spinner', ariaHidden: 'true' }), text));
}

export function showError(stateBox, message, onRetry) {
  stateBox.replaceChildren(
    el('div', { className: 'error-box' },
      el('strong', {}, 'Fehler: '), message,
      onRetry ? el('button', { type: 'button', onClick: onRetry }, 'Erneut versuchen') : null),
  );
}

export function showEmpty(stateBox, message) {
  stateBox.replaceChildren(el('p', { className: 'empty' }, message));
}

export function clearState(stateBox) {
  stateBox.replaceChildren();
}

// ---------- Rückmeldung ----------

let toastTimer;

/** Kurze Meldung unten rechts, verschwindet nach 3 Sekunden. */
export function toast(message, kind = 'success') {
  const box = document.getElementById('toast');
  box.textContent = message;
  box.className = `toast visible ${kind}`;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { box.className = 'toast'; }, 3000);
}
