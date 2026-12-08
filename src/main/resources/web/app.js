const state = { zone: "all", data: null, cards: new Map(), busy: false };
const keyInput = document.getElementById("key");
keyInput.value = localStorage.getItem("controlKey") || "";
keyInput.addEventListener("input", () => localStorage.setItem("controlKey", keyInput.value));

const toastEl = document.getElementById("toast");
let toastTimer = 0;
function toast(message) {
  toastEl.textContent = message;
  toastEl.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2600);
}

async function call(path, body) {
  const options = body === undefined
    ? {}
    : {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-Control-Key": keyInput.value },
        body: JSON.stringify(body)
      };
  const res = await fetch(path, options);
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    if (res.status === 401) {
      keyInput.focus();
    }
    throw new Error(data.error || "Request failed");
  }
  return data;
}

async function act(path, body) {
  try {
    await call(path, body);
    await refresh();
  } catch (e) {
    toast(e.message);
  }
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function buildCard(light) {
  const card = el("article", "light");
  const head = el("div", "light-head");
  const title = el("div");
  const name = el("b");
  const small = el("small");
  title.append(name, small);
  const badge = el("span", "badge");
  head.append(title, badge);

  const power = el("button", "power");
  const auto = el("button", "", "Auto");
  const repair = el("button", "", "Repair");
  const row1 = el("div", "row");
  row1.append(power, auto, repair);

  const slider = el("input");
  slider.type = "range";
  slider.min = "10";
  slider.max = "100";
  slider.step = "10";
  const out = el("output");
  const row2 = el("div", "row");
  row2.append(slider, out);

  const meta = el("div", "meta");
  const watts = el("span");
  const rated = el("span");
  meta.append(watts, rated);

  card.append(head, row1, row2, meta);

  power.addEventListener("click", () => act(`/api/lights/${light.id}/control`, { on: !card._on }));
  auto.addEventListener("click", () => act(`/api/lights/${light.id}/control`, { mode: "AUTO" }));
  repair.addEventListener("click", () => act(`/api/lights/${light.id}/repair`, {}));
  slider.addEventListener("input", () => (out.textContent = slider.value + "%"));
  slider.addEventListener("change", () => act(`/api/lights/${light.id}/control`, { on: true, brightness: Number(slider.value) }));

  card._parts = { name, small, badge, power, auto, repair, slider, out, watts, rated };
  return card;
}

function updateCard(card, light) {
  const p = card._parts;
  card._on = light.on;
  card.className = "light" + (light.on ? " on" : "") + (light.faulty ? " faulty" : "");
  p.name.textContent = light.name;
  p.small.textContent = light.id + " · " + light.zone;
  p.badge.textContent = light.faulty ? "Fault" : light.mode === "AUTO" ? "Auto" : "Manual";
  p.badge.className = "badge " + (light.faulty ? "fault" : light.mode === "AUTO" ? "auto" : "manual");
  p.power.textContent = light.on ? "On" : "Off";
  p.power.className = "power" + (light.on ? "" : " off");
  p.power.disabled = light.faulty;
  p.auto.disabled = light.faulty || light.mode === "AUTO";
  p.repair.hidden = !light.faulty;
  p.slider.disabled = light.faulty;
  if (document.activeElement !== p.slider) {
    p.slider.value = light.on ? light.brightness : 100;
    p.out.textContent = (light.on ? light.brightness : 0) + "%";
  }
  p.watts.textContent = light.watts + " W now";
  p.rated.textContent = light.ratedWatts + " W rated";
}

function renderStats(s) {
  const items = [
    ["Lights on", s.on + " / " + s.total, "amber"],
    ["Faults", s.faulty, s.faulty ? "red" : ""],
    ["Auto mode", s.auto, "green"],
    ["Power now", (s.powerWatts / 1000).toFixed(2) + " kW", ""],
    ["Energy used", s.energyKwh + " kWh", ""],
    ["Saved vs timer", s.savedPercent + "%", "green"]
  ];
  const root = document.getElementById("stats");
  root.replaceChildren(
    ...items.map(([label, value, tone]) => {
      const box = el("div", "stat " + tone);
      box.append(el("b", "", String(value)), el("span", "", label));
      return box;
    })
  );
}

function renderZones(zones) {
  const root = document.getElementById("zones");
  const names = ["all", ...zones];
  root.replaceChildren(
    ...names.map((z) => {
      const chip = el("button", "chip", z === "all" ? "All zones" : z);
      chip.setAttribute("aria-pressed", String(state.zone === z));
      chip.addEventListener("click", () => {
        state.zone = z;
        render();
      });
      return chip;
    })
  );
}

function renderMap(lights) {
  const canvas = document.getElementById("map");
  const ctx = canvas.getContext("2d");
  const w = canvas.width;
  const h = canvas.height;
  ctx.clearRect(0, 0, w, h);
  const lats = lights.map((l) => l.lat);
  const lngs = lights.map((l) => l.lng);
  const minLat = Math.min(...lats), maxLat = Math.max(...lats);
  const minLng = Math.min(...lngs), maxLng = Math.max(...lngs);
  const pad = 36;
  ctx.strokeStyle = "rgba(91,141,239,.12)";
  ctx.lineWidth = 1;
  for (let x = pad; x < w; x += 60) {
    ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, h); ctx.stroke();
  }
  for (let y = pad; y < h; y += 60) {
    ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(w, y); ctx.stroke();
  }
  lights.forEach((l) => {
    const x = pad + ((l.lng - minLng) / (maxLng - minLng || 1)) * (w - pad * 2);
    const y = h - pad - ((l.lat - minLat) / (maxLat - minLat || 1)) * (h - pad * 2);
    const selected = state.zone === "all" || state.zone === l.zone;
    ctx.globalAlpha = selected ? 1 : 0.25;
    if (l.on) {
      const glow = ctx.createRadialGradient(x, y, 0, x, y, 22);
      glow.addColorStop(0, "rgba(255,200,61,.55)");
      glow.addColorStop(1, "rgba(255,200,61,0)");
      ctx.fillStyle = glow;
      ctx.beginPath(); ctx.arc(x, y, 22, 0, Math.PI * 2); ctx.fill();
    }
    ctx.fillStyle = l.faulty ? "#ff5d6c" : l.on ? "#ffc83d" : "#6b7497";
    ctx.beginPath(); ctx.arc(x, y, 6, 0, Math.PI * 2); ctx.fill();
  });
  ctx.globalAlpha = 1;
}

function renderEvents(events) {
  const root = document.getElementById("events");
  root.replaceChildren(
    ...events.slice(0, 25).map((e) => {
      const li = el("li");
      li.append(el("time", "", e.time), el("span", "", e.message));
      return li;
    })
  );
}

function renderSettings(data) {
  const threshold = document.getElementById("threshold");
  const out = document.getElementById("thresholdOut");
  const dim = document.getElementById("dim");
  const speed = document.getElementById("speed");
  if (document.activeElement !== threshold) {
    threshold.value = data.settings.luxThreshold;
  }
  out.textContent = threshold.value + " lux";
  dim.checked = data.settings.dimAfterMidnight;
  if (document.activeElement !== speed) {
    speed.value = String(data.settings.speed);
  }
  document.getElementById("luxValue").textContent = Math.round(data.lux) + " lux";
  document.getElementById("luxBar").style.width = Math.min(100, (data.lux / 12000) * 100) + "%";
  document.getElementById("luxMark").style.left = Math.min(100, (data.settings.luxThreshold / 12000) * 100) + "%";
  document.getElementById("luxNote").textContent =
    data.lux < data.settings.luxThreshold
      ? "It is dark. Lights in auto mode are on."
      : "It is bright. Lights in auto mode are off.";
}

function render() {
  const data = state.data;
  if (!data) return;
  document.getElementById("clock").textContent = data.clock;
  renderStats(data.stats);
  renderSettings(data);
  renderZones(data.zones);
  renderMap(data.lights);
  renderEvents(data.events);

  const grid = document.getElementById("grid");
  const visible = data.lights.filter((l) => state.zone === "all" || l.zone === state.zone);
  const seen = new Set();
  visible.forEach((light) => {
    seen.add(light.id);
    let card = state.cards.get(light.id);
    if (!card) {
      card = buildCard(light);
      state.cards.set(light.id, card);
    }
    updateCard(card, light);
    grid.appendChild(card);
  });
  state.cards.forEach((card, id) => {
    if (!seen.has(id) && card.parentNode) card.remove();
  });
}

async function refresh() {
  if (state.busy) return;
  state.busy = true;
  try {
    state.data = await call("/api/state");
    render();
  } catch (e) {
    toast("Cannot reach the server");
  } finally {
    state.busy = false;
  }
}

document.querySelectorAll("[data-bulk]").forEach((btn) => {
  btn.addEventListener("click", () => {
    const kind = btn.dataset.bulk;
    const body = kind === "auto" ? { mode: "AUTO" } : { on: kind === "on", brightness: 100 };
    act(`/api/zones/${encodeURIComponent(state.zone)}/control`, body);
  });
});

document.getElementById("threshold").addEventListener("input", (e) => {
  document.getElementById("thresholdOut").textContent = e.target.value + " lux";
});
document.getElementById("threshold").addEventListener("change", (e) => act("/api/settings", { luxThreshold: Number(e.target.value) }));
document.getElementById("dim").addEventListener("change", (e) => act("/api/settings", { dimAfterMidnight: e.target.checked }));
document.getElementById("speed").addEventListener("change", (e) => act("/api/settings", { speed: Number(e.target.value) }));

refresh();
setInterval(refresh, 1500);
