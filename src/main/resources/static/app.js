"use strict";
const $ = (id) => document.getElementById(id);
let services = [];
let chosenContact = null;
let parsedMessage = null;
let chosenCandidate = null;

function toast(msg) {
  const t = $("toast");
  t.textContent = msg;
  t.hidden = false;
  setTimeout(() => { t.hidden = true; }, 3500);
}
function feedback(id, msg, ok) {
  const el = $(id);
  el.textContent = msg || "";
  el.className = "feedback " + (ok ? "ok" : "error");
}
async function api(path, options = {}) {
  const res = await fetch(path, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const err = new Error((data && data.error) || ("Erro " + res.status));
    err.data = data;
    throw err;
  }
  return data;
}
function fmtDateTime(iso) {
  if (!iso) return "horário a definir";
  const d = new Date(iso);
  return d.toLocaleDateString("pt-BR", { weekday: "short", day: "2-digit", month: "2-digit" })
    + " às " + d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}
function fmtTime(iso) {
  return new Date(iso).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });
}
function todayStr() {
  const d = new Date();
  return d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0")
    + "-" + String(d.getDate()).padStart(2, "0");
}
function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

// ---------- Abas ----------
document.querySelectorAll(".tabs button").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".tabs button").forEach((b) => b.classList.toggle("active", b === btn));
    document.querySelectorAll(".tab").forEach((t) =>
      t.classList.toggle("active", t.id === "tab-" + btn.dataset.tab));
    if (btn.dataset.tab === "agenda") loadAgenda();
    if (btn.dataset.tab === "pendentes") loadPending();
    if (btn.dataset.tab === "contatos") loadContacts();
    if (btn.dataset.tab === "servicos") loadServices();
  });
});

// ---------- Agenda ----------
async function loadAgenda() {
  const date = $("agendaDate").value || todayStr();
  const view = $("agendaView").value;
  const items = await api(`/api/appointments/${view}?date=${date}`);
  const list = $("agendaList");
  if (!items.length) {
    list.innerHTML = '<p class="empty">Nenhum horário marcado neste período.</p>';
  } else {
    list.innerHTML = items.map((a) => `
      <div class="item">
        <div class="time">${fmtDateTime(a.startAt)}</div>
        <div class="title">${esc(a.contact.name)}</div>
        <div class="sub">${esc(a.service ? a.service.name : "")} · ${esc(a.contact.phoneDisplay || "")}</div>
        <div class="actions">
          <a class="btn small" target="_blank" rel="noopener"
             href="https://wa.me/55${esc(a.contact.phone)}">Abrir no WhatsApp</a>
          <button class="btn small danger" onclick="cancelAppointment(${a.id})">Cancelar</button>
        </div>
      </div>`).join("");
  }
  updateNextClient();
}
async function updateNextClient() {
  try {
    const items = await api(`/api/appointments/day?date=${todayStr()}`);
    const now = new Date();
    const next = items.find((a) => new Date(a.endAt) > now);
    $("nextClient").textContent = next
      ? `Próximo: ${next.contact.name} às ${fmtTime(next.startAt)} (${next.service ? next.service.name : ""})`
      : "Nenhum cliente restante hoje.";
  } catch (e) { /* silencioso */ }
}
window.cancelAppointment = async (id) => {
  if (!confirm("Cancelar este horário?")) return;
  await api(`/api/appointments/${id}/cancel`, { method: "POST" });
  toast("Horário cancelado.");
  loadAgenda();
};
$("agendaDate").addEventListener("change", loadAgenda);
$("agendaView").addEventListener("change", loadAgenda);
$("prevDay").addEventListener("click", () => shiftDay(-1));
$("nextDay").addEventListener("click", () => shiftDay(1));
function shiftDay(delta) {
  const d = new Date($("agendaDate").value + "T12:00:00");
  d.setDate(d.getDate() + delta * ($("agendaView").value === "week" ? 7 : 1));
  $("agendaDate").value = d.toISOString().slice(0, 10);
  loadAgenda();
}

// ---------- Mensagem rápida ----------
$("msgParse").addEventListener("click", async () => {
  const text = $("msgText").value.trim();
  if (!text) return;
  try {
    parsedMessage = await api("/api/messages/parse", {
      method: "POST", body: JSON.stringify({ text }),
    });
    chosenCandidate = parsedMessage.candidates.length === 1 ? parsedMessage.candidates[0] : null;
    renderParseResult();
  } catch (e) { toast(e.message); }
});
function renderParseResult() {
  const p = parsedMessage;
  const box = $("msgResult");
  if (!p.complete) {
    box.innerHTML = `<div class="confirm-box">Não entendi tudo — faltou: ${esc(p.missing.join(", "))}.
      Tente algo como "João sexta 15h".</div>`;
    return;
  }
  let html = `<div class="confirm-box">
    <div class="title">Entendi: ${esc(p.nameQuery)} · ${p.date} às ${String(p.time).slice(0, 5)} · ${esc(p.serviceName)}</div>`;
  if (!p.slotFree) {
    html += `<p class="feedback error">Horário ocupado por ${esc(p.conflictWith || "outro cliente")}.
      ${p.nextFreeStart ? "Próximo livre: " + fmtDateTime(p.nextFreeStart) + "." : ""}</p>`;
  }
  if (p.candidates.length === 0) {
    html += `<p class="hint">Nenhum contato com esse nome. Cadastre rápido:</p>
      <label>Nome <input type="text" id="newName" value="${esc(p.nameQuery)}"></label>
      <label>Telefone (com DDD) <input type="tel" id="newPhone" placeholder="(11) 98765-4321"></label>`;
  } else if (p.candidates.length > 1 && !chosenCandidate) {
    html += `<p class="hint">Qual deles?</p>` + p.candidates.map((c) =>
      `<button class="btn candidate" onclick="chooseCandidate(${c.id})">${esc(c.name)} · ${esc(c.phoneDisplay || "")}</button>`
    ).join("");
  } else {
    html += `<p class="hint">Cliente: <strong>${esc(chosenCandidate.name)}</strong> (${esc(chosenCandidate.phoneDisplay || "")})</p>`;
  }
  html += `<button class="btn primary big" id="msgConfirm" ${p.slotFree ? "" : "disabled"}>Confirmar agendamento</button>
    <p id="msgFeedback" class="feedback"></p></div>`;
  box.innerHTML = html;
  const btn = $("msgConfirm");
  if (btn) btn.addEventListener("click", confirmMessage);
}
window.chooseCandidate = (id) => {
  chosenCandidate = parsedMessage.candidates.find((c) => c.id === id);
  renderParseResult();
};
async function confirmMessage() {
  const p = parsedMessage;
  const body = {
    contactId: chosenCandidate ? chosenCandidate.id : null,
    newContactName: $("newName") ? $("newName").value : null,
    newContactPhone: $("newPhone") ? $("newPhone").value : null,
    serviceId: p.serviceId, date: p.date, time: p.time, raw: p.raw,
  };
  try {
    const saved = await api("/api/messages/confirm", { method: "POST", body: JSON.stringify(body) });
    toast(`Marcado: ${saved.contact.name}, ${fmtDateTime(saved.startAt)}.`);
    $("msgText").value = "";
    $("msgResult").innerHTML = "";
    parsedMessage = null; chosenCandidate = null;
  } catch (e) {
    feedback("msgFeedback", e.message + (e.data && e.data.nextFreeStart
      ? " Próximo livre: " + fmtDateTime(e.data.nextFreeStart) + "." : ""), false);
  }
}

// ---------- Formulário manual ----------
$("formContactSearch").addEventListener("input", async (e) => {
  const q = e.target.value.trim();
  if (q.length < 2) { $("formContactResults").innerHTML = ""; return; }
  const contacts = await api(`/api/contacts?q=${encodeURIComponent(q)}`);
  $("formContactResults").innerHTML = contacts.slice(0, 6).map((c) =>
    `<button class="btn candidate" onclick="chooseFormContact(${c.id}, '${esc(c.name).replace(/'/g, "")}')">
       ${esc(c.name)} · ${esc(c.phoneDisplay || "")}</button>`).join("");
});
window.chooseFormContact = (id, name) => {
  chosenContact = { id, name };
  $("formContactChosen").textContent = "Cliente: " + name;
  $("formContactResults").innerHTML = "";
  $("formContactSearch").value = name;
};
$("formSave").addEventListener("click", async () => {
  if (!chosenContact) return feedback("formFeedback", "Busque e selecione o cliente.", false);
  const date = $("formDate").value, time = $("formTime").value;
  if (!date || !time) return feedback("formFeedback", "Informe data e hora.", false);
  try {
    const saved = await api("/api/appointments", {
      method: "POST",
      body: JSON.stringify({
        contactId: chosenContact.id,
        serviceId: Number($("formService").value),
        startAt: `${date}T${time}:00`,
      }),
    });
    feedback("formFeedback", `Marcado: ${saved.contact.name}, ${fmtDateTime(saved.startAt)}.`, true);
    toast("Horário marcado.");
  } catch (e) {
    feedback("formFeedback", e.message + (e.data && e.data.nextFreeStart
      ? " Próximo livre: " + fmtDateTime(e.data.nextFreeStart) + "." : ""), false);
  }
});

// ---------- Solicitações pendentes ----------
async function loadPending() {
  const items = await api("/api/appointments/pending");
  const badge = $("pendingBadge");
  badge.hidden = items.length === 0;
  badge.textContent = items.length;
  const list = $("pendingList");
  if (!items.length) {
    list.innerHTML = '<p class="empty">Nenhuma solicitação pendente.</p>';
    return;
  }
  list.innerHTML = items.map((a) => `
    <div class="item">
      <div class="title">${esc(a.contact.name)}</div>
      <div class="sub">${esc(a.contact.phoneDisplay || "")} · ${fmtDateTime(a.startAt)}
        ${a.service ? "· " + esc(a.service.name) : ""}</div>
      ${a.rawMessage ? `<div class="sub">"${esc(a.rawMessage)}"</div>` : ""}
      <div class="actions">
        <button class="btn small primary" onclick="approvePending(${a.id})">Aprovar</button>
        <button class="btn small danger" onclick="rejectPending(${a.id})">Recusar</button>
        <a class="btn small" target="_blank" rel="noopener"
           href="https://wa.me/55${esc(a.contact.phone)}">WhatsApp</a>
      </div>
    </div>`).join("");
}
window.approvePending = async (id) => {
  try {
    await api(`/api/appointments/${id}/approve`, { method: "POST", body: "{}" });
    toast("Solicitação aprovada.");
  } catch (e) { toast(e.message); }
  loadPending();
};
window.rejectPending = async (id) => {
  if (!confirm("Recusar esta solicitação?")) return;
  await api(`/api/appointments/${id}/reject`, { method: "POST" });
  loadPending();
};

// ---------- Contatos ----------
async function loadContacts() {
  const q = $("contactSearch").value.trim();
  const contacts = await api(`/api/contacts${q ? "?q=" + encodeURIComponent(q) : ""}`);
  $("contactCount").textContent = contacts.length + " contato(s)";
  $("contactList").innerHTML = contacts.slice(0, 200).map((c) => `
    <div class="item">
      <div class="title">${esc(c.name)}</div>
      <div class="sub">${esc(c.phoneDisplay || c.phone)}</div>
      <div class="actions">
        <a class="btn small" target="_blank" rel="noopener" href="https://wa.me/55${esc(c.phone)}">WhatsApp</a>
        <button class="btn small danger" onclick="deleteContact(${c.id})">Excluir</button>
      </div>
    </div>`).join("") || '<p class="empty">Nenhum contato encontrado.</p>';
}
$("contactSearch").addEventListener("input", () => loadContacts());
window.deleteContact = async (id) => {
  if (!confirm("Excluir este contato?")) return;
  await api(`/api/contacts/${id}`, { method: "DELETE" });
  loadContacts();
};
$("contactSave").addEventListener("click", async () => {
  try {
    await api("/api/contacts", {
      method: "POST",
      body: JSON.stringify({ name: $("contactName").value, phone: $("contactPhone").value }),
    });
    $("contactName").value = ""; $("contactPhone").value = "";
    feedback("contactFeedback", "Contato salvo.", true);
    loadContacts();
  } catch (e) { feedback("contactFeedback", e.message, false); }
});
$("vcfImport").addEventListener("click", async () => {
  const file = $("vcfFile").files[0];
  if (!file) return feedback("importFeedback", "Escolha o arquivo .vcf primeiro.", false);
  const form = new FormData();
  form.append("file", file);
  feedback("importFeedback", "Importando...", true);
  try {
    const res = await fetch("/api/contacts/import", { method: "POST", body: form });
    const data = await res.json().catch(() => null);
    if (!res.ok) throw new Error((data && data.error) || "Falha na importação.");
    feedback("importFeedback",
      `Pronto: ${data.imported} importado(s), ${data.duplicates} duplicado(s), ` +
      `${data.invalid} ignorado(s) de ${data.totalCards} contatos no arquivo.`, true);
    loadContacts();
  } catch (e) { feedback("importFeedback", e.message, false); }
});

// ---------- Serviços ----------
async function loadServices() {
  services = await api("/api/services");
  $("formService").innerHTML = services.map((s) =>
    `<option value="${s.id}">${esc(s.name)} (${s.durationMinutes} min)</option>`).join("");
  $("serviceList").innerHTML = services.map((s) => `
    <div class="item">
      <div class="title">${esc(s.name)}</div>
      <div class="sub">${s.durationMinutes} min${s.price != null ? " · R$ " + Number(s.price).toFixed(2).replace(".", ",") : ""}</div>
      <div class="actions">
        <button class="btn small danger" onclick="deleteService(${s.id})">Excluir</button>
      </div>
    </div>`).join("");
}
window.deleteService = async (id) => {
  if (!confirm("Excluir este serviço?")) return;
  await api(`/api/services/${id}`, { method: "DELETE" });
  loadServices();
};
$("serviceSave").addEventListener("click", async () => {
  try {
    await api("/api/services", {
      method: "POST",
      body: JSON.stringify({
        name: $("serviceName").value,
        durationMinutes: Number($("serviceDuration").value),
        price: $("servicePrice").value ? Number($("servicePrice").value) : null,
      }),
    });
    $("serviceName").value = ""; $("servicePrice").value = "";
    feedback("serviceFeedback", "Serviço salvo.", true);
    loadServices();
  } catch (e) { feedback("serviceFeedback", e.message, false); }
});

// ---------- Início ----------
$("agendaDate").value = todayStr();
$("formDate").value = todayStr();
loadServices().then(loadAgenda).then(loadPending).catch((e) => toast(e.message));
