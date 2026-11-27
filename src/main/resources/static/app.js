const api = '/api/tasks';
const form = document.querySelector('#task-form');
const formTitle = document.querySelector('#form-title');
const saveButton = document.querySelector('#save');
const cancelButton = document.querySelector('#cancel');
const list = document.querySelector('#tasks');
const message = document.querySelector('#message');
const loading = document.querySelector('#loading');
const empty = document.querySelector('#empty');
const filters = {
  form: document.querySelector('#filters'),
  title: document.querySelector('#filter-title'),
  status: document.querySelector('#filter-status'),
};
const fields = {
  id: document.querySelector('#task-id'),
  title: document.querySelector('#title'),
  description: document.querySelector('#description'),
  status: document.querySelector('#status'),
  priority: document.querySelector('#priority'),
};

const STATUS_LABELS = { PENDING: 'Pendente', IN_PROGRESS: 'Em andamento', DONE: 'Concluída' };
const PRIORITY_LABELS = { LOW: 'Baixa', MEDIUM: 'Média', HIGH: 'Alta' };

/** Rótulo em português; um valor desconhecido ou ausente não quebra a tela. */
function label(labels, value) {
  return labels[value] ?? value ?? 'Não informada';
}

/** Erro devolvido pela API no formato ApiError: mensagem, status HTTP e erros por campo. */
class ApiError extends Error {
  constructor(message, status, errors = {}) {
    super(message);
    this.status = status;
    this.errors = errors;
  }
}

function notify(text, type = 'success') {
  message.textContent = text;
  message.className = type;
}

function clearFieldErrors() {
  form.querySelectorAll('[data-error-for]').forEach((slot) => { slot.textContent = ''; });
  Object.values(fields).forEach((input) => input.removeAttribute('aria-invalid'));
}

/** Mostra cada erro junto do seu campo; erros sem campo na tela (ex.: body, id) vão para a mensagem geral. */
function showError(error) {
  clearFieldErrors();
  const others = [];
  Object.entries(error.errors ?? {}).forEach(([field, text]) => {
    const slot = form.querySelector(`[data-error-for="${field}"]`);
    if (slot && fields[field]) {
      slot.textContent = text;
      fields[field].setAttribute('aria-invalid', 'true');
    } else {
      others.push(`${field}: ${text}`);
    }
  });
  const status = error.status ? ` (HTTP ${error.status})` : '';
  const details = others.length ? ` — ${others.join('; ')}` : '';
  notify(`${error.message}${status}${details}`, 'error');
}

function reset() {
  form.reset();
  fields.id.value = '';
  formTitle.textContent = 'Nova tarefa';
  cancelButton.hidden = true;
  clearFieldErrors();
}

async function request(url, options = {}) {
  let response;
  try {
    response = await fetch(url, { headers: { 'Content-Type': 'application/json' }, ...options });
  } catch {
    throw new ApiError('Não foi possível conectar ao servidor', 0);
  }
  if (response.status === 204) return null;
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new ApiError(data.message || 'Falha na operação', response.status, data.errors);
  return data;
}

/** Monta /api/tasks com os filtros preenchidos, ex.: /api/tasks?title=copilot&status=PENDING */
function listUrl() {
  const params = new URLSearchParams();
  const title = filters.title.value.trim();
  if (title) params.set('title', title);
  if (filters.status.value) params.set('status', filters.status.value);
  const query = params.toString();
  return query ? `${api}?${query}` : api;
}

let loadCount = 0;

async function load() {
  const current = ++loadCount;
  loading.hidden = false;
  empty.hidden = true;
  try {
    const tasks = await request(listUrl());
    if (current !== loadCount) return; // uma busca mais nova já foi disparada; descarta esta resposta
    list.innerHTML = '';
    tasks.forEach(render);
    const filtered = listUrl() !== api;
    empty.textContent = filtered ? 'Nenhuma tarefa encontrada para os filtros.' : 'Nenhuma tarefa cadastrada ainda.';
    empty.hidden = tasks.length > 0;
  } catch (e) {
    if (current !== loadCount) return;
    list.innerHTML = '';
    showError(e);
  } finally {
    if (current === loadCount) loading.hidden = true;
  }
}

let searchTimer;
filters.title.addEventListener('input', () => {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(load, 300); // espera a pessoa parar de digitar
});
filters.status.addEventListener('change', load);
filters.form.addEventListener('submit', (e) => {
  e.preventDefault();
  clearTimeout(searchTimer);
  load();
});
document.querySelector('#clear-filters').onclick = () => {
  clearTimeout(searchTimer);
  filters.form.reset();
  load();
};

function render(task) {
  const li = document.createElement('li');
  li.className = 'task';
  li.innerHTML = `<div class="row"><div><h3></h3><p></p><span class="badge status"></span> <span class="badge priority"></span></div><div class="task-actions"><button class="edit secondary">Editar</button><button class="delete">Excluir</button></div></div>`;
  li.querySelector('h3').textContent = task.title;
  li.querySelector('p').textContent = task.description || 'Sem descrição';
  li.querySelector('.badge.status').textContent = label(STATUS_LABELS, task.status);
  const priority = li.querySelector('.badge.priority');
  priority.textContent = `Prioridade ${label(PRIORITY_LABELS, task.priority).toLowerCase()}`;
  if (task.priority) priority.classList.add(`priority-${task.priority.toLowerCase()}`);

  li.querySelector('.edit').onclick = () => {
    clearFieldErrors();
    fields.id.value = task.id;
    fields.title.value = task.title;
    fields.description.value = task.description || '';
    fields.status.value = task.status;
    fields.priority.value = task.priority ?? 'MEDIUM';
    formTitle.textContent = 'Editar tarefa';
    cancelButton.hidden = false;
    scrollTo({ top: 0, behavior: 'smooth' });
  };

  const deleteButton = li.querySelector('.delete');
  deleteButton.onclick = async () => {
    if (!confirm(`Excluir "${task.title}"?`)) return;
    deleteButton.disabled = true;
    try {
      await request(`${api}/${task.id}`, { method: 'DELETE' });
      notify('Tarefa excluída.');
      load();
    } catch (e) {
      showError(e);
      deleteButton.disabled = false;
    }
  };
  list.appendChild(li);
}

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  const payload = {
    title: fields.title.value,
    description: fields.description.value,
    status: fields.status.value,
    priority: fields.priority.value,
  };
  const id = fields.id.value;
  saveButton.disabled = true;
  saveButton.textContent = 'Salvando...';
  try {
    await request(id ? `${api}/${id}` : api, { method: id ? 'PUT' : 'POST', body: JSON.stringify(payload) });
    notify(id ? 'Tarefa atualizada.' : 'Tarefa criada.');
    reset();
    load();
  } catch (err) {
    showError(err);
  } finally {
    saveButton.disabled = false;
    saveButton.textContent = 'Salvar';
  }
});

cancelButton.onclick = reset;
document.querySelector('#reload').onclick = load;
load();
