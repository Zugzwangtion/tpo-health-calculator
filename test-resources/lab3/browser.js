// Сценарий выполняется в Chrome. Во фрейме загружается штатная страница приложения.
const frame = document.querySelector('iframe');

function openPage() {
  return new Promise(resolve => {
    frame.addEventListener('load', resolve, { once: true });
    frame.src = '/';
  });
}

function element(qa) {
  const control = frame.contentDocument.querySelector(`[data-qa="${qa}"]`);
  if (!control) throw new Error(`Элемент ${qa} недоступен.`);
  return control;
}

function visible(qa) {
  const control = element(qa);
  return control.getClientRects().length > 0
    && frame.contentWindow.getComputedStyle(control).visibility === 'visible';
}

function enabled(qa) {
  return !element(qa).disabled;
}

function value(qa) {
  return element(qa).value;
}

function text(qa) {
  return visible(qa) ? element(qa).innerText.replace(/[\u00a0\u202f]/g, ' ') : '';
}

function interact(qa) {
  if (!visible(qa) || !enabled(qa)) throw new Error(`Элемент ${qa} скрыт или выключен.`);
  return element(qa);
}

function input(qa, newValue) {
  const control = interact(qa);
  control.focus();
  control.value = newValue;
  control.dispatchEvent(new Event('input', { bubbles: true }));
}

function click(qa) {
  interact(qa).click();
}

function submit() {
  return new Promise((resolve, reject) => {
    const panel = element('result-panel');
    const observer = new MutationObserver(() => {
      if (panel.getAttribute('aria-busy') === 'false') {
        observer.disconnect();
        resolve();
      }
    });
    observer.observe(panel, { attributeFilter: ['aria-busy'] });
    try {
      click('calculate-button');
      if (panel.getAttribute('aria-busy') !== 'true') {
        throw new Error('Нажатие «Рассчитать» не запустило расчёт.');
      }
    } catch (error) {
      observer.disconnect();
      reject(error);
    }
  });
}

function errorState() {
  return {
    error: visible('validation-error') ? text('validation-error') : '',
    result: visible('calculation-results'),
    placeholder: visible('result-placeholder'),
    ready: enabled('calculate-button') && enabled('height-input'),
  };
}

async function run(scenario) {
  let observation;
  try {
    await openPage();
    observation = await scenario();
  } catch (error) {
    observation = { scenarioError: error.stack || String(error) };
  }
  await fetch('/__lab3/observation', { method: 'POST', body: new URLSearchParams(observation) });
}
