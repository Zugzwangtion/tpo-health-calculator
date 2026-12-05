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
  document.getElementById('height-output').textContent = heightInput.value === '' ? '—' : `${heightInput.value} см`;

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

function syncNumber(input, range) {
  // Не исправляем введённые пользователем ошибки молча: их проверит сервер.
  if (input.value !== '' && Number.isFinite(input.valueAsNumber)) {
    range.value = String(Math.min(Number(range.max), Math.max(Number(range.min), input.valueAsNumber)));
  }
  updateFigures();
}

heightInput.addEventListener('input', () => syncNumber(heightInput, heightRange));
ageInput.addEventListener('input', () => syncNumber(ageInput, ageRange));
heightRange.addEventListener('input', () => {
  heightInput.value = heightRange.value;
  updateFigures();
});
ageRange.addEventListener('input', () => {
  ageInput.value = ageRange.value;
  updateFigures();
});
form.querySelectorAll('input[name="sex"]').forEach(input => input.addEventListener('change', updateFigures));
form.elements.activity.addEventListener('change', () => {
  document.getElementById('activity-hint').textContent = activityHints[form.elements.activity.value];
});
updateFigures();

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

// Изменённые поля больше не соответствуют старому результату.
form.addEventListener('input', clearResult);
form.addEventListener('change', clearResult);
form.addEventListener('submit', async (event) => {
  event.preventDefault();
  clearResult();
  button.disabled = true;
  form.querySelectorAll('input, select').forEach(input => input.disabled = true);
  panel.setAttribute('aria-busy', 'true');
  try {
    // FormData не включает disabled-поля, поэтому читаем значения явно.
    const body = new URLSearchParams({
      sex: form.querySelector('input[name="sex"]:checked')?.value || '',
      age: form.elements.age.value,
      height: form.elements.height.value,
      weight: form.elements.weight.value,
      activity: form.elements.activity.value,
      waist: form.elements.waist.value,
    });
    const response = await fetch('/api/calculate', {
      method: 'POST', body, signal: AbortSignal.timeout(10000),
    });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error || 'Не удалось выполнить расчёт.');
    document.getElementById('bmi').textContent = decimal.format(data.bmi);
    document.getElementById('category').textContent = data.category;
    showCalorieGoals(data);
    document.getElementById('resting').textContent = integer.format(data.restingCalories);
    document.getElementById('harris-benedict').textContent = integer.format(data.harrisBenedictCalories);
    document.getElementById('bmr-difference').textContent =
      integer.format(Math.abs(data.harrisBenedictCalories - data.restingCalories));
    const hasWaistRatio = Number.isFinite(data.waistToHeightRatio);
    document.getElementById('waist-result-line').hidden = !hasWaistRatio;
    document.getElementById('waist-ratio').textContent = hasWaistRatio
      ? decimal.format(data.waistToHeightRatio) : '';
    empty.hidden = true;
    results.hidden = false;
  } catch (exception) {
    error.textContent = exception instanceof TypeError || exception.name === 'TimeoutError'
      ? 'Нет связи с сервером. Проверьте, что Java-сервер запущен.' : exception.message;
    error.hidden = false;
  } finally {
    button.disabled = false;
    form.querySelectorAll('input, select').forEach(input => input.disabled = false);
    panel.setAttribute('aria-busy', 'false');
  }
});
