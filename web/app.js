const form = document.getElementById('calculator');
const button = document.getElementById('submit');
const error = document.getElementById('error');
const results = document.getElementById('results');
const empty = document.getElementById('empty');
const panel = document.getElementById('result-panel');
const decimal = new Intl.NumberFormat('ru-RU', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const integer = new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 0 });
const heightInput = document.getElementById('height');
const ageInput = document.getElementById('age');
const heightRange = document.getElementById('height-range');
const ageRange = document.getElementById('age-range');
const units = form.elements.units;
const clearSaved = document.getElementById('clear-saved');
const storageStatus = document.getElementById('storage-status');
const storageKey = 'health-calculator.inputs.v1';
const centimetersPerInch = 2.54;
const factors = { height: centimetersPerInch, weight: 0.45359237, waist: centimetersPerInch,
  navyWaist: centimetersPerInch, neck: centimetersPerInch, hips: centimetersPerInch };
const measurements = Object.keys(factors);
const defaults = Object.fromEntries(measurements.map(name => [name, form.elements[name].value]));
let metric = { ...defaults };
const decimalInput = /^[+-]?\d+(?:\.\d+)?$/;
// До 15 значащих цифр убирают артефакты двоичного умножения при вводе в дюймах или фунтах.
const wireNumber = new Intl.NumberFormat('en-US', { useGrouping: false, maximumSignificantDigits: 15 });
const activityHints = {
  low: 'Сидячий образ жизни, мало движения и нет регулярных тренировок.',
  light: 'Сидячая работа, прогулки и 1–2 лёгкие тренировки в неделю.',
  moderate: 'Около 3 тренировок в неделю или активная работа с постоянным движением.',
  high: 'Интенсивные тренировки 5–6 раз в неделю или тяжёлая физическая работа.',
};

function ageLabel(age) {
  const lastTwo = age % 100;
  const last = age % 10;
  if (lastTwo >= 11 && lastTwo <= 14) return `${age} лет`;
  if (last === 1) return `${age} год`;
  if (last >= 2 && last <= 4) return `${age} года`;
  return `${age} лет`;
}

function updateFigures() {
  const female = form.querySelector('input[name="sex"]:checked').value === 'female';
  const adult = female ? '#woman' : '#man';
  const elder = female ? '#elder-woman' : '#elder-man';
  const heightFigure = document.getElementById('height-figure');
  heightFigure.querySelector('use').setAttribute('href', adult);
  heightFigure.setAttribute('aria-label', female ? 'Женская фигура' : 'Мужская фигура');

  // Ползунок и линия роста используют одинаковую шкалу.
  const height = Number(heightRange.value);
  const figureHeight = 95 + (height - 100) / 150 * 165;
  heightFigure.style.height = `${figureHeight}px`;
  heightFigure.style.width = `${figureHeight / 2}px`;
  document.getElementById('height-guide').style.bottom = `${10 + figureHeight * 0.965}px`;
  document.getElementById('height-output').textContent = heightInput.value === '' ? '—'
    : `${heightInput.value} ${units.value === 'imperial' ? 'дюйм.' : 'см'}`;

  const age = Number(ageRange.value);
  const ageFigure = document.getElementById('age-figure');
  ageFigure.querySelector('use').setAttribute('href', age >= 60 ? elder : adult);
  ageFigure.style.height = `${age < 60 ? 90 + (age - 18) / 42 * 12 : 102 - (age - 60) / 40 * 16}px`;
  ageFigure.style.transform = `rotate(${age >= 60 ? (age - 60) / 40 * 7 : 0}deg)`;
  document.getElementById('elder-figure').querySelector('use').setAttribute('href', elder);
  const label = ageInput.value === '' ? '—' : ageLabel(Number(ageInput.value));
  document.getElementById('age-output').textContent = label;
  document.getElementById('age-caption').textContent = label;
}

function syncRange(value, range) {
  // Не исправляем введённые пользователем ошибки молча: их проверит сервер.
  const number = Number(value);
  if (value !== '' && Number.isFinite(number)) range.value = String(number);
}

// При переключении меняется только отображение. Пересчёт в СИ идёт при вводе.
function showMeasurement(name) {
  const input = form.elements[name];
  const imperial = units.value === 'imperial';
  const value = Number(metric[name]);
  input.value = imperial && decimalInput.test(metric[name]) && Number.isFinite(value)
    ? String(Math.round(value / factors[name])) : metric[name];
  input.labels[0].querySelector('[data-unit]').textContent = name === 'weight'
    ? (imperial ? 'фунт.' : 'кг') : (imperial ? 'дюйм.' : 'см');
}

function showUnits() {
  measurements.forEach(showMeasurement);
  const imperial = units.value === 'imperial';
  for (const [input, min, max] of [[heightInput, 100, 250], [form.elements.weight, 30, 300]]) {
    const factor = imperial ? factors[input.name] : 1;
    input.min = String(Math.ceil(min / factor));
    input.max = String(Math.floor(max / factor));
    input.step = !imperial && input.name === 'weight' ? '0.1' : '1';
  }
  document.getElementById('ruler-span').textContent = imperial
    ? Math.round(Number(heightRange.max) / centimetersPerInch) : heightRange.max;
  document.getElementById('ruler-span-2').textContent = imperial
    ? Math.round(Number(heightRange.min) / centimetersPerInch) : heightRange.min;
  heightRange.setAttribute('aria-label', imperial ? 'Рост в дюймах' : 'Рост в сантиметрах');
}

function updateForm() {
  form.dataset.mode = form.elements.mode.value;
  const female = form.elements.sex.value === 'female';
  document.getElementById('hips-label').hidden = !female;
  document.getElementById('hips-guide').hidden = !female;
  document.getElementById('abdomen-tape').toggleAttribute('hidden', female);
  document.getElementById('waist-tape').toggleAttribute('hidden', !female);
  const waistLabel = female ? 'Талия' : 'Живот';
  document.getElementById('navy-waist-label').textContent = waistLabel;
  document.getElementById('waist-guide-title').textContent = waistLabel;
  document.getElementById('waist-guide-text').textContent = female ? 'В самом узком месте.' : 'На уровне пупка.';
  document.getElementById('activity-hint').textContent = activityHints[form.elements.activity.value];
  syncRange(metric.height, heightRange);
  syncRange(ageInput.value, ageRange);
  updateFigures();
  const sliderHeight = units.value === 'imperial'
    ? Math.round(Number(heightRange.value) / centimetersPerInch) + ' дюйм.'
    : heightRange.value + ' см';
  heightRange.setAttribute('aria-valuetext', sliderHeight);
}

function restoreInputs() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey));
    if (!saved) return;
    for (const name of measurements) {
      if (typeof saved.metric?.[name] === 'string') metric[name] = saved.metric[name];
    }
    if (typeof saved.age === 'string') ageInput.value = saved.age;
    if (saved.sex === 'female') form.elements.sex.value = 'female';
    if (Object.hasOwn(activityHints, saved.activity)) form.elements.activity.value = saved.activity;
    if (saved.units === 'imperial') units.value = 'imperial';
  } catch {
    // Калькулятор работает и при недоступном или повреждённом хранилище.
  }
}

function saveInputs() {
  try {
    localStorage.setItem(storageKey, JSON.stringify({
      metric, units: units.value, sex: form.elements.sex.value,
      age: ageInput.value, activity: form.elements.activity.value,
    }));
    storageStatus.textContent = 'Введённые данные сохраняются в этом браузере.';
  } catch {
    storageStatus.textContent = 'Браузер не смог сохранить данные.';
  }
}

restoreInputs();
showUnits();
updateForm();

function showCalorieGoals({ dailyCalories }) {
  const fastLoss = dailyCalories - 600;
  const weightLoss = dailyCalories - 300;
  // Значения в диапазоне низкокалорийных диет NICE требуют наблюдения специалиста.
  document.getElementById('fast-loss').textContent = fastLoss > 1200 ? integer.format(fastLoss) : '—';
  document.getElementById('weight-loss').textContent = weightLoss > 1200 ? integer.format(weightLoss) : '—';
  document.getElementById('daily').textContent = integer.format(dailyCalories);
  document.getElementById('weight-gain').textContent = integer.format(dailyCalories + 300);

  document.getElementById('calorie-goals-note').hidden = fastLoss > 1200;
}

function clearResult() {
  results.hidden = true;
  empty.hidden = false;
  error.hidden = true;
}

form.addEventListener('input', ({ target }) => {
  if (target.name === 'units') {
    showUnits();
  } else if (target === heightRange) {
    metric.height = heightRange.value;
    showMeasurement('height');
  } else if (target === ageRange) {
    ageInput.value = ageRange.value;
  } else if (target.name === 'sex') {
    // Для мужской и женской формул точка измерения талии различается.
    metric.navyWaist = '';
    showMeasurement('navyWaist');
  } else if (measurements.includes(target.name)) {
    const value = target.value.trim().replace(',', '.');
    const converted = Number(value) * factors[target.name];
    metric[target.name] = units.value === 'imperial' && decimalInput.test(value)
      && Number.isFinite(converted) ? wireNumber.format(converted) : value;
  }
  updateForm();
  clearResult();
  saveInputs();
});

clearSaved.addEventListener('click', () => {
  try {
    localStorage.removeItem(storageKey);
    storageStatus.textContent = 'Сохранённые данные удалены.';
  } catch {
    storageStatus.textContent = 'Браузер не смог удалить сохранённые данные.';
  }
  const mode = form.elements.mode.value;
  form.reset();
  form.elements.mode.value = mode;
  metric = { ...defaults };
  showUnits();
  updateForm();
  clearResult();
});

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  clearResult();
  button.disabled = true;
  clearSaved.disabled = true;
  form.querySelectorAll('input, select').forEach(input => input.disabled = true);
  panel.setAttribute('aria-busy', 'true');
  try {
    // FormData не включает disabled-поля, поэтому читаем значения явно.
    const sex = form.elements.sex.value;
    const navy = form.elements.mode.value === 'navy';
    const body = new URLSearchParams({ sex, height: metric.height });
    const fields = navy
      ? { mode: 'navy', navyWaist: metric.navyWaist, neck: metric.neck, hips: sex === 'female' ? metric.hips : '' }
      : { age: ageInput.value, weight: metric.weight, waist: metric.waist, activity: form.elements.activity.value };
    for (const [name, value] of Object.entries(fields)) body.set(name, value);
    const response = await fetch('/api/calculate', {
      method: 'POST', body, signal: AbortSignal.timeout(10000),
    });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || 'Не удалось выполнить расчёт.');
    if (navy) {
      document.getElementById('body-fat-percent').textContent = `${decimal.format(data.bodyFatPercent)} %`;
    } else {
      showBmi(data);
    }
    empty.hidden = true;
    results.hidden = false;
  } catch (exception) {
    error.textContent = exception instanceof TypeError || exception.name === 'TimeoutError'
      ? 'Нет связи с сервером. Проверьте, что Java-сервер запущен.' : exception.message;
    error.hidden = false;
  } finally {
    button.disabled = false;
    clearSaved.disabled = false;
    form.querySelectorAll('input, select').forEach(input => input.disabled = false);
    panel.setAttribute('aria-busy', 'false');
  }
});

function showBmi(data) {
  document.getElementById('bmi').textContent = decimal.format(data.bmi);
  document.getElementById('category').textContent = data.category;
  showCalorieGoals(data);
  document.getElementById('resting').textContent = integer.format(data.restingCalories);
  document.getElementById('harris-benedict').textContent = integer.format(data.harrisBenedictCalories);
  document.getElementById('bmr-difference').textContent =
    integer.format(Math.abs(data.harrisBenedictCalories - data.restingCalories));
  const hasWaistRatio = Number.isFinite(data.waistToHeightRatio);
  document.getElementById('waist-result-line').hidden = !hasWaistRatio;
  document.getElementById('waist-ratio').textContent = hasWaistRatio ? decimal.format(data.waistToHeightRatio) : '';
}
