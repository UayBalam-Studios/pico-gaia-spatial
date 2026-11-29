// Gaia catalog editor: the page. Edits go to the server's draft as you type; Publish writes the repo (docs/maintenance.md).
import { Viewer } from "./viewer.js";

const TOKEN = document.querySelector('meta[name="gaia-token"]').content;
const $ = (id) => document.getElementById(id);
const SAVE_DELAY_MS = 400;
const BUILD_DELAY_MS = 500;
const ID_PATTERN = /^[a-z]{3,16}$/;
const GROUP_NAMES = { PLANTS: "Plants", STRUCTURES: "Structures" };
const KIND_HELP = {
  PLANT: "Can sit in a container; plants only warn as too close.",
  STRUCTURE: "Plain structure.",
  CONTAINER: "Plants inside it sit on its soil (surface) and don't overlap it.",
  FENCE: "Duplicates end to end; fences don't warn about each other.",
  GROUND: "Ground cover; ground items don't warn about each other.",
};
const RENDER_HELP = {
  opaque: "Solid, from the opaque atlas",
  glass: "Gaia's flat glass, 26% see-through",
  transparent: "See-through, from the alpha atlas",
  hidden: "Left out",
};

class ApiError extends Error {
  constructor(status, body) {
    super(body.error || `HTTP ${status}`);
    this.status = status;
    this.problems = body.problems || [];
  }
}

async function api(method, path, body, headers = {}) {
  const init = { method, headers: { "X-Gaia-Token": TOKEN, ...headers } };
  if (body instanceof Blob) {
    init.body = body;
  } else if (body !== undefined) {
    init.body = JSON.stringify(body);
    init.headers["Content-Type"] = "application/json";
  }
  const response = await fetch(path, init);
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new ApiError(response.status, data);
  return data;
}

/** A DOM element: el("div", { class: "x", onclick: f }, children…). Text always goes in as text, never as HTML. */
function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value === undefined || value === null || value === false) continue;
    if (key === "class") node.className = value;
    else if (key === "text") node.textContent = value;
    else if (key.startsWith("on")) node.addEventListener(key.slice(2), value);
    else if (key === "style") Object.assign(node.style, value);
    else if (key === "value" || key === "checked" || key === "disabled" || key === "readOnly" || key === "selected") node[key] = value;
    else node.setAttribute(key, value === true ? "" : value);
  }
  for (const child of children.flat(Infinity)) {
    if (child === null || child === undefined || child === false) continue;
    node.append(child instanceof Node ? child : String(child));
  }
  return node;
}

const S = {
  server: null,
  revision: 0,
  catalog: null,
  sources: null,
  uploads: {},
  problems: [],
  differences: [],
  selected: null,
  tab: "details",
  builds: {},
  buildErrors: {},
  building: {},
  uploading: null,
  importing: new Set(),
  framed: null,
  dirty: false,
  saveError: null,
  buildAfterSave: false,
};
let saveTimer = 0;
let buildTimer = 0;
let saveChain = Promise.resolve();
let viewer = null;

// Lookups.

const items = () => S.catalog.items;
const itemById = (id) => items().find((item) => item.id === id);
const entryOf = (id) => S.sources.models[id];
const config = () => S.server.config;
const publishedCatalog = () => S.server.published.catalog;
const publishedSources = () => S.server.published.sources;
const isPublished = (id) => publishedCatalog().items.some((item) => item.id === id);
const hasFactory = (id) => S.server.factories.includes(id);
const same = (a, b) => JSON.stringify(a) === JSON.stringify(b);

function itemChanged(item) {
  const before = publishedCatalog().items.find((i) => i.id === item.id);
  return !before || !same(before, item) || !same(publishedSources().models[item.id], entryOf(item.id)) || Boolean(S.uploads[item.id]);
}

function draftChanged() {
  return !same(S.catalog, publishedCatalog()) || !same(S.sources, publishedSources()) || Object.keys(S.uploads).length > 0;
}

/** The draft's problems and each built model's check results (height, overhang, hull). */
function allProblems() {
  const built = Object.entries(S.builds).filter(([id]) => itemById(id)).flatMap(([, info]) => info.problems || []);
  return [...S.problems, ...built];
}

function problemsFor(id) {
  return allProblems().filter((p) => p.where === id || p.where.startsWith(`${id}.`));
}

function worstLevel(problems) {
  if (problems.some((p) => p.level === "error")) return "error";
  if (problems.some((p) => p.level === "warning")) return "warning";
  return "ok";
}

function trianglesOf(id) {
  const build = S.builds[id];
  if (build) return build.meta.triangles;
  const meta = S.server.meta[id];
  return meta && entryOf(id) && same(entryOf(id), publishedSources().models[id]) ? meta.triangles : null;
}

const round = (value, digits) => Math.round(value * 10 ** digits) / 10 ** digits;
const ceilStep = (value, step) => round(Math.ceil(value / step - 1e-9) * step, 2);
const megabytes = (bytes) => (bytes >= 1048576 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`);
const count = (n) => (n === null || n === undefined ? "—" : n.toLocaleString("en-US"));

// Saving and building.

function scheduleSave({ build = false } = {}) {
  S.dirty = true;
  if (build) S.buildAfterSave = true;
  clearTimeout(saveTimer);
  saveTimer = setTimeout(save, SAVE_DELAY_MS);
  renderStatus();
}

function save() {
  clearTimeout(saveTimer);
  saveChain = saveChain.then(doSave, doSave);
  return saveChain;
}

async function doSave() {
  if (!S.dirty) return;
  S.dirty = false;
  renderStatus("saving");
  try {
    const result = await api("PUT", "/api/draft", { revision: S.revision, catalog: S.catalog, sources: S.sources });
    S.revision = result.revision;
    S.problems = result.problems;
    S.differences = result.differences || S.differences;
    S.saveError = null;
  } catch (error) {
    S.saveError = error.status === 409 ? "The draft changed in another tab: reload the page" : error.message;
  }
  refreshFieldErrors();
  renderItems();
  renderStatus();
  renderChecksCount();
  if (S.tab === "checks") renderPanel();
  if (S.buildAfterSave && !S.dirty) {
    S.buildAfterSave = false;
    scheduleBuild();
  }
}

function scheduleBuild() {
  clearTimeout(buildTimer);
  buildTimer = setTimeout(() => build(S.selected), BUILD_DELAY_MS);
}

async function build(id) {
  if (!id || !itemById(id)) return;
  if (!entryOf(id)) {
    delete S.builds[id];
    S.buildErrors[id] = null;
    showModel();
    return;
  }
  await save();
  const ticket = (S.building[id] = (S.building[id] || 0) + 1);
  if (S.tab === "model" && S.selected === id) renderPanel();
  renderStageNote();
  try {
    const info = await api("POST", `/api/items/${id}/build`);
    if (S.building[id] !== ticket) return;
    S.builds[id] = info;
    S.buildErrors[id] = null;
  } catch (error) {
    if (S.building[id] !== ticket) return;
    S.buildErrors[id] = error.message;
    delete S.builds[id];
  } finally {
    if (S.building[id] === ticket) delete S.building[id];
  }
  if (S.selected === id) {
    showModel();
    if (S.tab !== "details") renderPanel();
  }
  renderItems();
  renderChecksCount();
}

// The 3D view.

function showModel() {
  const item = itemById(S.selected);
  viewer.setItem(item || null);
  const info = item && S.builds[item.id];
  renderStageNote();
  if (!info) {
    viewer.show(null);
    return;
  }
  const base = `/api/build/${info.key}/`;
  const meta = info.meta;
  const source = {
    gmesh: `${base}models/${item.id}.gmesh`,
    opaque: meta.texture ? `${base}models/${meta.texture}` : "/api/assets/models/palette.png",
    opaqueUnlit: meta.texture ? `${base}models/${meta.texture}` : "/api/assets/models/palette_baked.png",
    alpha: meta.alphaTexture ? `${base}models/${meta.alphaTexture}` : null,
  };
  viewer.show(source).then(() => {
    if (S.framed !== item.id) {
      S.framed = item.id;
      viewer.frameModel();
    }
  }).catch((error) => setStageNote(`The view couldn't load the model: ${error.message}`));
}

function setStageNote(text) {
  const note = $("stage-note");
  note.hidden = !text;
  note.textContent = text || "";
}

function renderStageNote() {
  const id = S.selected;
  if (!id || !itemById(id)) return setStageNote("Select an item, or add one.");
  if (S.uploading === id) return setStageNote("Uploading and reading the file…");
  if (S.building[id]) return setStageNote(S.builds[id] ? "" : "Building the model…");
  if (S.buildErrors[id]) return setStageNote(S.buildErrors[id]);
  if (!entryOf(id)) return setStageNote("No model yet: open the Model tab and upload a GLB.");
  setStageNote("");
}

// The item list.

function renderItems() {
  const list = $("item-list");
  const keep = list.scrollTop;
  list.replaceChildren();
  for (const group of config().groups) {
    const inGroup = items().filter((item) => item.group === group);
    list.append(el("div", { class: "group", text: `${GROUP_NAMES[group] || group} · ${inGroup.length}` }));
    inGroup.forEach((item, index) => list.append(itemRow(item, index, inGroup.length)));
  }
  const strays = items().filter((item) => !config().groups.includes(item.group));
  if (strays.length) {
    list.append(el("div", { class: "group", text: "No group" }));
    strays.forEach((item) => list.append(itemRow(item, 0, 1)));
  }
  list.scrollTop = keep;
}

function thumbOf(item) {
  const info = S.builds[item.id];
  if (info) return `/api/build/${info.key}/thumbs/${item.id}.png`;
  if (S.server.meta[item.id] && same(entryOf(item.id), publishedSources().models[item.id])) {
    return `/api/assets/thumbs/${item.id}.png?v=${(S.server.prd.publishedSha || "").slice(0, 8)}`;
  }
  return null;
}

function initials(name) {
  return (name || "?").split(/\s+/).filter(Boolean).slice(0, 2).map((w) => w[0].toUpperCase()).join("");
}

function itemRow(item, index, total) {
  const thumb = thumbOf(item);
  const entry = entryOf(item.id);
  const level = worstLevel(problemsFor(item.id));
  const triangles = trianglesOf(item.id);
  const move = (by) => (event) => {
    event.stopPropagation();
    moveItem(item.id, by);
  };
  const row = el(
    "div",
    {
      class: "item", role: "button", tabindex: "0", "aria-current": String(item.id === S.selected),
      onclick: () => select(item.id),
      onkeydown: (event) => {
        if (event.key === "Enter" || event.key === " ") {
          event.preventDefault();
          select(item.id);
        }
      },
    },
    thumb
      ? el("img", { src: thumb, alt: "" })
      : el("div", { class: "thumb-empty", style: { background: /^#[0-9a-f]{6}$/.test(item.swatch) ? item.swatch : "#8c8c8c" }, text: initials(item.name) }),
    el(
      "div",
      {},
      el("div", { class: "name", text: item.name || "(no name)" }),
      el(
        "div",
        { class: "sub" },
        el("span", { class: `state-dot ${level}${itemChanged(item) ? " changed" : ""}`, title: itemChanged(item) ? "Changed in this draft" : "" }),
        el("span", { text: item.id }),
        triangles !== null ? el("span", { text: `${count(triangles)} tris` }) : null,
        !isPublished(item.id) ? el("span", { class: "badge new", text: "New" }) : null,
        entry && entry.source === "glb" ? el("span", { class: "badge glb", text: "GLB" }) : null,
      ),
    ),
    el(
      "div",
      { class: "move" },
      el("button", { type: "button", class: "icon ghost", "aria-label": `Move ${item.name || item.id} up`, disabled: index === 0, onclick: move(-1), text: "▲" }),
      el("button", { type: "button", class: "icon ghost", "aria-label": `Move ${item.name || item.id} down`, disabled: index === total - 1, onclick: move(1), text: "▼" }),
    ),
  );
  return row;
}

function moveItem(id, by) {
  const list = items();
  const item = itemById(id);
  const sameGroup = list.filter((i) => i.group === item.group);
  const at = sameGroup.indexOf(item);
  const other = sameGroup[at + by];
  if (!other) return;
  const a = list.indexOf(item);
  const b = list.indexOf(other);
  [list[a], list[b]] = [list[b], list[a]];
  scheduleSave();
  renderItems();
}

function select(id) {
  if (S.selected === id) return;
  S.selected = id;
  renderItems();
  renderPanel();
  showModel();
  if (entryOf(id) && !S.builds[id]) build(id);
}

// The panel.

function renderTabs() {
  for (const tab of document.querySelectorAll(".tabs [data-tab]")) {
    tab.setAttribute("aria-selected", String(tab.dataset.tab === S.tab));
  }
}

function renderPanel() {
  renderTabs();
  const body = $("panel-body");
  const keep = body.scrollTop;
  const item = itemById(S.selected);
  let content;
  if (S.tab === "checks") content = checksTab();
  else if (!item) content = el("p", { class: "lead", text: "Select an item on the left, or add one." });
  else content = S.tab === "model" ? modelTab(item) : detailsTab(item);
  body.replaceChildren(content);
  body.scrollTop = keep;
}

function renderChecksCount() {
  const badge = $("checks-count");
  const problems = allProblems();
  const errors = problems.filter((p) => p.level === "error").length;
  const warnings = problems.filter((p) => p.level === "warning").length;
  badge.hidden = !errors && !warnings;
  badge.textContent = String(errors || warnings);
  badge.className = errors ? "count" : "count warning";
}

function errorsAt(where) {
  return S.problems.filter((p) => p.level === "error" && p.where === where);
}

/** A labeled input whose problems (`where`) show under it and refresh after each save. */
function field(label, input, where, help) {
  const errors = errorsAt(where);
  return el(
    "label",
    { class: `field${errors.length ? " invalid" : ""}`, "data-where": where },
    el("span", { text: label }),
    input,
    el("span", { class: "err", text: errors.map((e) => e.message).join("; ") }),
    help ? el("span", { class: "help", text: help }) : null,
  );
}

function refreshFieldErrors() {
  for (const node of document.querySelectorAll(".field[data-where]")) {
    const errors = errorsAt(node.dataset.where);
    node.classList.toggle("invalid", errors.length > 0);
    const slot = node.querySelector(".err");
    if (slot) slot.textContent = errors.map((e) => e.message).join("; ");
  }
}

function textInput(value, onInput, props = {}) {
  return el("input", { type: "text", value: value ?? "", oninput: (e) => onInput(e.target.value), ...props });
}

function numberInput(value, onInput, props = {}) {
  return el("input", {
    type: "number", inputmode: "decimal", value: value ?? "", step: "0.01",
    oninput: (e) => onInput(e.target.value.trim() === "" ? null : Number(e.target.value)), ...props,
  });
}

function selectInput(options, value, onChange, props = {}) {
  return el("select", { onchange: (e) => onChange(e.target.value), ...props },
    options.map(([v, label]) => el("option", { value: v, selected: v === value, text: label })));
}

function detailsTab(item) {
  const id = item.id;
  const set = (key) => (value) => {
    item[key] = value;
    scheduleSave({ build: ["modelScale", "footprintW", "footprintD", "heightM"].includes(key) });
    if (key === "name") renderItems();
    if (["footprintW", "footprintD", "heightM", "insetM", "surfaceY"].includes(key)) viewer.setItem(item);
  };
  const isFence = id === config().fenceId;
  const container = item.kind === "CONTAINER";
  const fixtures = S.server.fixtures[id] || [];
  return el(
    "div",
    {},
    el("div", { class: "title-row" },
      el("h3", { text: item.name || "(no name)" }),
      el("button", { type: "button", class: "small danger", disabled: isFence, title: isFence ? "“Fence this edge” needs the fence panel" : "", onclick: () => deleteItem(id), text: "Delete" })),
    el("p", { class: "lead", text: isPublished(id) ? `Id ${id}: saved plans refer to it, so it can't change.` : `New item ${id}: it needs a model before Publish.` }),
    el("div", { class: "grid2" },
      field("Id", textInput(id, () => {}, { readOnly: true }), `${id}.id`),
      field("Name", textInput(item.name, set("name")), `${id}.name`)),
    field("Note", textInput(item.note, set("note")), `${id}.note`, "A few words under the name, like “Needs full sun”."),
    field("Description", el("textarea", { value: item.desc ?? "", oninput: (e) => set("desc")(e.target.value) }), `${id}.desc`),
    el("div", { class: "grid2" },
      field("Group", selectInput(config().groups.map((g) => [g, GROUP_NAMES[g] || g]), item.group, (group) => moveToGroup(item, group)), `${id}.group`),
      field("Kind", selectInput(config().kinds.map((k) => [k, k[0] + k.slice(1).toLowerCase()]), item.kind, (kind) => setKind(item, kind), { disabled: isFence }),
        `${id}.kind`, KIND_HELP[item.kind])),
    el("h4", { text: "Size (meters)" }),
    el("div", { class: "grid3" },
      field("Footprint W", numberInput(item.footprintW, set("footprintW"), { min: config().footprint[0], max: config().footprint[1] }), `${id}.footprintW`),
      field("Footprint D", numberInput(item.footprintD, set("footprintD"), { min: config().footprint[0], max: config().footprint[1] }), `${id}.footprintD`),
      field("Height", numberInput(item.heightM, set("heightM"), { min: 0.01, max: config().maxHeight }), `${id}.heightM`)),
    el("p", { class: "lead", text: "W runs along the item's left–right axis, D front to back. The model must be within 0.10 m of the height." }),
    container ? el("div", { class: "grid2" },
      field("Inset", numberInput(item.insetM, set("insetM"), { min: 0, max: config().maxInset }), `${id}.insetM`, "How far in from the edge plants count as inside."),
      field("Soil surface", numberInput(item.surfaceY, set("surfaceY"), { min: 0, max: config().maxSurface }), `${id}.surfaceY`, "The height plants inside stand on.")) : null,
    el("h4", { text: "Look" }),
    el("div", { class: "grid2" },
      field("Swatch", el("div", { class: "inline" },
        el("input", { type: "color", value: /^#[0-9a-f]{6}$/.test(item.swatch) ? item.swatch : "#8cc154", "aria-label": "Swatch color", oninput: (e) => {
          set("swatch")(e.target.value.toLowerCase());
          e.target.nextSibling.value = e.target.value.toLowerCase();
        } }),
        textInput(item.swatch, (v) => set("swatch")(v.trim().toLowerCase()), { "aria-label": "Swatch hex" })), `${id}.swatch`, "The 2D map, boxes and fallback tiles use it."),
      field("Model scale", numberInput(item.modelScale, set("modelScale"), { min: 0.01, max: config().maxScale }), `${id}.modelScale`, "Multiplies the model (0–2). Imports keep 1 and use the Model tab's scale.")),
    el("h4", { text: "Estimated prices" }),
    el("div", { class: "grid3" }, config().regions.map((region) =>
      field(region, numberInput(item.price?.[region], (v) => {
        item.price = { ...(item.price || {}), [region]: v };
        scheduleSave();
      }, { step: "1", min: 0 }), `${id}.price.${region}`))),
    el("div", { class: "row-actions" },
      el("button", { type: "button", class: "small", onclick: () => {
        const mxn = item.price?.MXN;
        if (!Number.isInteger(mxn)) return;
        item.price = { ...item.price, USD: Math.floor((20 * mxn + 184) / 368), GBP: Math.floor((20 * mxn + 245) / 490) };
        scheduleSave();
        renderPanel();
      }, text: "USD and GBP from MXN (D-19)" })),
    el("p", { class: "lead", text: "Always shown as “Est.”, never as Amazon prices." }),
    el("h4", { text: "Buy links" }),
    (item.links || []).map((link, index) => linkCard(item, link, index)),
    (item.links || []).length < config().maxLinks
      ? el("button", { type: "button", class: "small", onclick: () => {
          item.links = [...(item.links || []), { label: "", termEs: "" }];
          scheduleSave();
          renderPanel();
        }, text: "+ Add a link" })
      : null,
    fixtures.length ? el("p", { class: "lead", text: `Fixture plans that place it: ${fixtures.join(", ")}.` }) : null,
  );
}

function linkCard(item, link, index) {
  const id = item.id;
  const where = `${id}.links[${index}]`;
  const set = (key) => (value) => {
    if (key === "termEnGb" && !value.trim()) delete link.termEnGb;
    else link[key] = value;
    scheduleSave();
  };
  return el("div", { class: "link-card" },
    el("div", { class: "head" },
      el("span", { text: `Link ${index + 1}` }),
      item.links.length > 1 ? el("button", { type: "button", class: "icon ghost", "aria-label": `Remove link ${index + 1}`, onclick: () => {
        item.links.splice(index, 1);
        scheduleSave();
        renderPanel();
      }, text: "Remove" }) : null),
    field("Button label (US search term)", textInput(link.label, set("label")), `${where}.label`),
    el("div", { class: "grid2" },
      field("Mexico search term (Spanish)", textInput(link.termEs, set("termEs")), `${where}.termEs`),
      field("UK search term", textInput(link.termEnGb, set("termEnGb"), { placeholder: "Same as the label" }), `${where}.termEnGb`)));
}

/** Puts [item] last in its group, keeping the groups in DATA-01's order. */
function insertInGroup(item) {
  const list = items();
  const at = list.indexOf(item);
  if (at >= 0) list.splice(at, 1);
  const order = config().groups;
  const rank = order.indexOf(item.group);
  let index = list.findIndex((other) => order.indexOf(other.group) > rank);
  if (index < 0) index = list.length;
  list.splice(index, 0, item);
}

function moveToGroup(item, group) {
  if (item.group === group) return;
  item.group = group;
  insertInGroup(item);
  scheduleSave();
  renderItems();
  renderPanel();
}

function setKind(item, kind) {
  item.kind = kind;
  S.buildAfterSave = true;
  if (kind === "CONTAINER") {
    item.insetM = item.insetM ?? 0.05;
    item.surfaceY = item.surfaceY ?? Math.min(round((item.heightM || 0.3) * 0.75, 2), config().maxSurface);
  } else {
    delete item.insetM;
    delete item.surfaceY;
  }
  scheduleSave();
  renderPanel();
  viewer.setItem(item);
}

// The Model tab.

function modelTab(item) {
  const id = item.id;
  const entry = entryOf(id);
  const info = S.builds[id];
  const glb = entry && entry.source === "glb";
  const factory = hasFactory(id);
  const chooseFactory = () => {
    const published = publishedSources().models[id];
    S.sources.models[id] = published && published.source === "factory" ? { ...published } : { source: "factory", seed: config().seed + items().indexOf(item) };
    scheduleSave({ build: true });
    renderPanel();
  };
  const importing = glb || S.importing.has(id) || !entry;
  const choice = el("div", { class: "choice", role: "radiogroup", "aria-label": "Where the model comes from" },
    el("label", { class: factory ? "" : "disabled" },
      el("input", { type: "radio", name: "source", checked: !importing, disabled: !factory, onchange: () => {
        S.importing.delete(id);
        chooseFactory();
      } }),
      el("span", {}, "Built-in", el("small", { text: factory ? "Gaia's procedural low-poly model." : "No built-in model has this id." }))),
    el("label", {},
      el("input", { type: "radio", name: "source", checked: importing, onchange: () => {
        const published = publishedSources().models[id];
        if (published && published.source === "glb") {
          S.sources.models[id] = JSON.parse(JSON.stringify(published));
          scheduleSave({ build: true });
        } else {
          S.importing.add(id);
        }
        renderPanel();
      } }),
      el("span", {}, "Imported GLB", el("small", { text: "Your own model, with its textures." }))));
  return el("div", {},
    el("div", { class: "title-row" }, el("h3", { text: item.name || id })),
    el("p", { class: "lead", text: "The model is checked against the catalog box: within 0.10 m of the height, and parts below 0.5 m inside the footprint (not for plants)." }),
    choice,
    importing ? uploadZone(item, entry) : null,
    glb ? glbSettings(item, entry) : null,
    entry && entry.source === "factory" && !importing ? factorySettings(item) : null,
    entry ? buildReport(item, info) : null);
}

function uploadZone(item, entry) {
  const id = item.id;
  const input = el("input", { type: "file", accept: ".glb,.gltf", hidden: true, onchange: (e) => e.target.files[0] && uploadFile(id, e.target.files[0]) });
  const upload = S.uploads[id];
  const current = upload ? `${upload.name} (${megabytes(upload.bytes)}, not published yet)` : entry && entry.source === "glb" ? `design/models/${entry.file}` : null;
  const zone = el("div", {
    class: "drop",
    ondragover: (e) => {
      e.preventDefault();
      zone.classList.add("over");
    },
    ondragleave: () => zone.classList.remove("over"),
    ondrop: (e) => {
      e.preventDefault();
      zone.classList.remove("over");
      const file = e.dataTransfer.files[0];
      if (file) uploadFile(id, file);
    },
  },
  S.uploading === id ? el("span", {}, el("span", { class: "spinner" }), " Uploading…") : el("span", {},
    current ? el("span", {}, "Model: ", el("strong", { text: current }), el("br")) : null,
    "Drop a .glb here, or ", el("button", { type: "button", class: "small", onclick: () => input.click(), text: current ? "Replace the file" : "Choose a file" })),
  input);
  return zone;
}

function glbSettings(item, entry) {
  const id = item.id;
  const info = S.builds[id];
  const change = ({ build = true, panel = false } = {}) => {
    scheduleSave({ build });
    if (panel) renderPanel();
  };
  const rotation = entry.rotationDeg || [0, 0, 0];
  const turn = (axis, by) => () => {
    rotation[axis] = round((((rotation[axis] + by) % 360) + 540) % 360 - 180, 3);
    entry.rotationDeg = rotation;
    change({ panel: true });
  };
  const scale = (factor) => () => {
    entry.scale = round(entry.scale * factor, 6);
    change({ panel: true });
  };
  const override = (key, fallback) =>
    el("div", { class: "inline" },
      el("input", { type: "checkbox", checked: entry[key] !== null && entry[key] !== undefined, "aria-label": `Own ${key}`, onchange: (e) => {
        entry[key] = e.target.checked ? fallback : null;
        change({ panel: true });
      } }),
      entry[key] !== null && entry[key] !== undefined
        ? el("input", { type: "range", min: 0, max: 1, step: 0.01, value: entry[key], "aria-label": key, oninput: (e) => {
            entry[key] = Number(e.target.value);
            e.target.nextSibling.textContent = Number(e.target.value).toFixed(2);
            change();
          } })
        : el("span", { class: "help", text: "App default" }),
      entry[key] !== null && entry[key] !== undefined ? el("span", { text: Number(entry[key]).toFixed(2) }) : null);
  const materials = entry.materials || [];
  const inspect = info && info.inspect;
  return el("div", {},
    el("h4", { text: "Scale and turn" }),
    el("div", { class: "grid2" },
      field("Scale", numberInput(entry.scale, (v) => {
        entry.scale = v;
        change();
      }, { step: "0.001", min: 0 }), `${id}.scale`, "The file's units times this are meters."),
      el("div", { class: "field" }, el("span", { text: "Quick" }), el("div", { class: "row-actions" },
        el("button", { type: "button", class: "small", disabled: !info, onclick: () => fitHeight(item), text: "Fit to catalog height" }),
        el("button", { type: "button", class: "small", onclick: scale(0.01), text: "cm → m" }),
        el("button", { type: "button", class: "small", onclick: scale(0.0254), text: "in → m" })))),
    el("div", { class: "grid3" }, ["X (tip)", "Y (turn)", "Z (roll)"].map((label, axis) =>
      field(`${label} °`, numberInput(rotation[axis], (v) => {
        rotation[axis] = v ?? 0;
        entry.rotationDeg = rotation;
        change();
      }, { step: "1" }), `${id}.rotationDeg`))),
    el("div", { class: "row-actions" },
      el("button", { type: "button", class: "small", onclick: turn(1, -90), text: "Turn −90°" }),
      el("button", { type: "button", class: "small", onclick: turn(1, 90), text: "Turn +90°" }),
      el("button", { type: "button", class: "small", onclick: turn(0, -90), text: "Tip −90° (Z-up file)" }),
      el("button", { type: "button", class: "small", onclick: turn(0, 90), text: "Tip +90°" })),
    el("p", { class: "lead", text: "The front of the model faces +Z, toward you at the start: the app turns items from there." }),
    el("h4", { text: "Textures" }),
    el("div", { class: "grid2" },
      field("Atlas size", selectInput(config().textureSizes.map((s) => [String(s), `${s} × ${s}`]), String(entry.textureSize), (v) => {
        entry.textureSize = Number(v);
        change({ panel: true });
      }), `${id}.textureSize`, "Each model's materials share one atlas this big at most."),
      field(`JPEG quality ${entry.jpegQuality}`, el("input", { type: "range", min: config().jpegQuality[0], max: config().jpegQuality[1], step: 1, value: entry.jpegQuality, oninput: (e) => {
        entry.jpegQuality = Number(e.target.value);
        e.target.parentNode.querySelector("span").textContent = `JPEG quality ${entry.jpegQuality}`;
        change();
      } }), `${id}.jpegQuality`)),
    el("div", { class: "grid2" },
      field("Roughness", override("roughness", 0.9), `${id}.roughness`),
      field("Metallic", override("metallic", 0), `${id}.metallic`)),
    el("h4", { text: "Materials" }),
    materials.length ? el("table", { class: "materials" },
      el("thead", {}, el("tr", {}, el("th", { text: "Material" }), el("th", { text: "Draws as" }), el("th", { text: "Both sides" }))),
      el("tbody", {}, materials.map((material, index) => el("tr", { class: inspect && inspect.materials[index] && !inspect.materials[index].used ? "unused" : "" },
        el("td", { text: material.name }),
        el("td", {}, selectInput(config().renders.map((r) => [r, r[0].toUpperCase() + r.slice(1)]), material.render, (v) => {
          material.render = v;
          change();
        }, { title: RENDER_HELP[material.render], "aria-label": `${material.name} draws as` })),
        el("td", {}, el("input", { type: "checkbox", checked: material.doubleSided, "aria-label": `${material.name} on both sides`, onchange: (e) => {
          material.doubleSided = e.target.checked;
          change();
        } })))))) : el("p", { class: "lead", text: "Upload a file to list its materials." }),
    el("p", { class: "lead", text: "Glass draws as Gaia's flat glass. See-through needs the headset to confirm texture alpha; if leaves look wrong there, try Solid." }),
    el("h4", { text: "Credits" }),
    field("Credit", textInput(entry.credit, (v) => {
      entry.credit = v;
      change({ build: false });
    }, { placeholder: "Who made it" }), `${id}.credit`),
    el("div", { class: "grid2" },
      field("License", textInput(entry.license, (v) => {
        entry.license = v;
        change({ build: false });
      }, { placeholder: "For example CC BY 4.0" }), `${id}.license`),
      field("Source URL", textInput(entry.sourceUrl, (v) => {
        entry.sourceUrl = v;
        change({ build: false });
      }, { placeholder: "Where it came from" }), `${id}.sourceUrl`)));
}

function factorySettings(item) {
  const id = item.id;
  return el("div", {},
    el("h4", { text: "Scale" }),
    el("div", { class: "grid2" },
      field("Model scale", numberInput(item.modelScale, (v) => {
        item.modelScale = v;
        scheduleSave({ build: true });
      }, { min: 0.01, max: config().maxScale }), `${id}.modelScale`, "0–2 times the built-in model."),
      el("div", { class: "field" }, el("span", { text: "Quick" }), el("div", { class: "row-actions" },
        el("button", { type: "button", class: "small", disabled: !S.builds[id], onclick: () => fitHeight(item), text: "Fit to catalog height" })))));
}

function fitHeight(item) {
  const info = S.builds[item.id];
  const entry = entryOf(item.id);
  if (!info || !(item.heightM > 0) || !(info.meta.height > 0)) return;
  const raw = info.meta.height / info.scale;
  if (entry.source === "glb") {
    entry.scale = round(item.heightM / raw / (item.modelScale || 1), 6);
  } else {
    item.modelScale = Math.min(config().maxScale, Math.max(0.01, round(item.heightM / raw, 3)));
  }
  scheduleSave({ build: true });
  renderPanel();
}

function fromModel(item, keys) {
  const info = S.builds[item.id];
  if (!info) return;
  const meta = info.meta;
  const [low, high] = config().footprint;
  if (keys.includes("height")) item.heightM = Math.min(config().maxHeight, round(meta.height, 2));
  if (keys.includes("footprint")) {
    item.footprintW = Math.min(high, Math.max(low, ceilStep(meta.max[0] - meta.min[0], config().sizeStep)));
    item.footprintD = Math.min(high, Math.max(low, ceilStep(meta.max[2] - meta.min[2], config().sizeStep)));
  }
  if (keys.includes("swatch") && info.stats.averageColor) item.swatch = info.stats.averageColor;
  scheduleSave({ build: !keys.includes("swatch") });
  viewer.setItem(item);
  renderItems();
  renderPanel();
}

function buildReport(item, info) {
  const id = item.id;
  const busy = Boolean(S.building[id]);
  const error = S.buildErrors[id];
  if (!info) {
    return el("div", {}, el("h4", { text: "Build" }),
      busy ? el("p", { class: "lead" }, el("span", { class: "spinner" }), " Building…")
        : error ? el("ul", { class: "problems" }, el("li", { class: "error", text: error }))
        : el("button", { type: "button", class: "small", onclick: () => build(id), text: "Build" }));
  }
  const meta = info.meta;
  const stats = info.stats;
  const width = meta.max[0] - meta.min[0];
  const depth = meta.max[2] - meta.min[2];
  const fileBytes = Object.values(info.sizes || {}).reduce((a, b) => a + b, 0);
  const slots = stats.slotTriangles ? Object.entries(stats.slotTriangles).map(([slot, n]) => `${["solid", "glass", "see-through"][slot]} ${count(n)}`).join(" · ") : null;
  const stat = (value, label) => el("div", { class: "stat" }, el("b", { text: value }), el("span", { text: label }));
  const problems = info.problems || [];
  return el("div", {},
    el("h4", {}, "Build ", busy ? el("span", { class: "spinner", "aria-label": "Rebuilding" }) : null),
    el("div", { class: "thumb-row" },
      el("img", { src: `/api/build/${info.key}/thumbs/${id}.png`, alt: `${item.name || id} thumbnail` }),
      el("div", {},
        el("div", { text: `${width.toFixed(2)} × ${depth.toFixed(2)} m, ${meta.height.toFixed(2)} m tall` }),
        el("div", { class: "help", text: `Catalog: ${item.footprintW} × ${item.footprintD} m, ${item.heightM} m tall` }),
        el("div", { class: "row-actions" },
          el("button", { type: "button", class: "small", onclick: () => fromModel(item, ["height", "footprint"]), text: "Use the model's size" }),
          stats.averageColor ? el("button", { type: "button", class: "small", onclick: () => fromModel(item, ["swatch"]), text: "Swatch from model" }) : null))),
    el("div", { class: "stats" },
      stat(count(meta.triangles), "triangles"),
      stat(count(stats.vertices), "vertices"),
      stat(String(stats.drawCalls), "draw calls per item"),
      stat(stats.texturePx ? `${stats.texturePx} px` : "palette", "opaque atlas"),
      stat(stats.alphaPx ? `${stats.alphaPx} px` : "—", "see-through atlas"),
      stat(megabytes(fileBytes), "in the APK")),
    slots ? el("p", { class: "lead", text: `Triangles by part: ${slots}.` }) : null,
    stats.gpuBytes ? el("p", { class: "lead", text: `About ${megabytes(stats.gpuBytes)} of texture memory per open view (the garden and the 3D preview each hold one).` }) : null,
    problems.length ? el("ul", { class: "problems" }, problems.map((p) => el("li", { class: p.level, text: p.message }))) : el("p", { class: "ok-note", text: "Passes the model checks." }));
}

// The Checks tab.

function checksTab() {
  const order = { error: 0, warning: 1, info: 2 };
  const problems = allProblems().sort((a, b) => order[a.level] - order[b.level]);
  const prd = S.server.prd;
  const triangles = items().map((item) => ({ item, n: trianglesOf(item.id) })).filter((t) => t.n !== null).sort((a, b) => b.n - a.n);
  const total = triangles.reduce((sum, t) => sum + t.n, 0);
  const heaviest = triangles[0];
  return el("div", {},
    el("h3", { text: "Checks" }),
    el("p", { class: "lead", text: "Errors block Publish. Warnings and notes don't." }),
    problems.length
      ? el("ul", { class: "problems" }, problems.map((p) => {
          const id = p.where.split(".")[0];
          return el("li", { class: p.level },
            itemById(id) ? el("span", { class: "where", role: "link", tabindex: "0", onclick: () => {
              S.tab = "details";
              select(id);
              renderPanel();
            }, text: p.where }) : el("span", { class: "where", text: p.where }),
            el("span", { text: p.message }));
        }))
      : el("p", { class: "ok-note", text: "No problems in the draft." }),
    el("h4", { text: "Against PRD §6.3" }),
    S.differences.length
      ? el("div", {},
          el("p", { class: "lead", text: `${S.differences.length} differences. The release checks accept them once a content pass records the published catalog in docs/PROGRESS.md.` }),
          el("div", { class: "diff", text: S.differences.join("\n") }))
      : el("p", { class: "ok-note", text: "The draft matches §6.3." }),
    el("div", { class: "row-actions" },
      el("button", { type: "button", class: "small", onclick: contentPass, text: prd.recorded ? `Content pass recorded (${prd.recorded})` : "Record a content pass for the published catalog" })),
    el("h4", { text: "Numbers" }),
    el("div", { class: "stats" },
      el("div", { class: "stat" }, el("b", { text: count(total) }), el("span", { text: "triangles, one of each item" })),
      el("div", { class: "stat" }, el("b", { text: heaviest ? count(heaviest.n) : "—" }), el("span", { text: heaviest ? `heaviest: ${heaviest.item.name}` : "heaviest" })),
      el("div", { class: "stat" }, el("b", { text: megabytes(S.server.assetBytes) }), el("span", { text: `published assets, of the APK's ${megabytes(config().apkBudget)}` }))),
    heaviest ? el("p", { class: "lead", text: `The 3D preview draws models up to ${count(config().previewTriangles)} triangles in a plan, then boxes: about ${count(Math.floor(config().previewTriangles / heaviest.n))} of ${heaviest.item.name}. PERF-07 aims for ${count(config().gardenTriangles)} in a 200-item garden. These are for information only.` }) : null);
}

// Actions.

async function uploadFile(id, file) {
  if (file.size > config().maxUpload) {
    await dialog({ title: "File too big", body: [el("p", { text: `${file.name} is ${megabytes(file.size)}; the limit is ${megabytes(config().maxUpload)} (GitHub refuses files over 100 MB). Reduce its textures or mesh in Blender.` })], actions: [["OK", "ok", "primary"]] });
    return;
  }
  await save();
  S.uploading = id;
  renderPanel();
  renderStageNote();
  try {
    const result = await api("POST", `/api/items/${id}/upload`, file, { "X-Gaia-Filename": encodeURIComponent(file.name) });
    const item = itemById(id);
    const previous = entryOf(id);
    const entry = result.entry;
    if (!previous || previous.source !== "glb") {
      item.modelScale = 1.0;
      const raw = result.inspect.max[1] - result.inspect.min[1];
      if (raw > 0 && item.heightM > 0) entry.scale = round(item.heightM / raw, 6);
    }
    S.sources.models[id] = entry;
    S.importing.delete(id);
    S.uploads[id] = { name: file.name, bytes: result.bytes, sha: result.sha };
    delete S.builds[id];
    S.framed = null;
    S.uploading = null;
    scheduleSave({ build: true });
    renderPanel();
    if (result.warnings.length) {
      await dialog({ title: "Imported, with notes", body: [el("ul", { class: "problems" }, result.warnings.map((w) => el("li", { class: "warning", text: w })))], actions: [["OK", "ok", "primary"]] });
    }
  } catch (error) {
    S.uploading = null;
    renderPanel();
    renderStageNote();
    await dialog({ title: "That file can't be imported", body: [el("p", { text: error.message })], actions: [["OK", "ok", "primary"]] });
  }
}

async function addItem() {
  const id = el("input", { type: "text", required: true, pattern: "[a-z]{3,16}", placeholder: "pond", "aria-label": "Id" });
  const name = el("input", { type: "text", placeholder: "Garden pond", "aria-label": "Name" });
  const group = selectInput(config().groups.map((g) => [g, GROUP_NAMES[g] || g]), "STRUCTURES", () => {});
  const error = el("span", { class: "err" });
  const body = [
    el("p", { text: "The id is permanent once published: saved plans refer to it. 3–16 lowercase letters." }),
    el("label", { class: "field" }, el("span", { text: "Id" }), id, error),
    el("label", { class: "field" }, el("span", { text: "Name" }), name),
    el("label", { class: "field" }, el("span", { text: "Group" }), group),
  ];
  for (;;) {
    const answer = await dialog({ title: "Add an item", body, actions: [["Cancel", "cancel", "ghost"], ["Add", "add", "primary"]] });
    if (answer !== "add") return;
    const value = id.value.trim();
    if (!ID_PATTERN.test(value)) error.textContent = "3–16 lowercase letters, nothing else.";
    else if (itemById(value)) error.textContent = "Another item has this id.";
    else if (items().length >= config().maxItems) error.textContent = `The catalog holds ${config().maxItems} items at most.`;
    else break;
  }
  const item = {
    id: id.value.trim(), group: group.value, kind: group.value === "PLANTS" ? "PLANT" : "STRUCTURE", name: name.value.trim(), note: "", desc: "",
    footprintW: 1.0, footprintD: 1.0, heightM: 1.0, modelScale: 1.0, swatch: "#8cc154", price: { MXN: 0, USD: 0, GBP: 0 },
    links: [{ label: "", termEs: "" }],
  };
  insertInGroup(item);
  S.importing.add(item.id);
  S.tab = "model";
  select(item.id);
  scheduleSave();
}

async function deleteItem(id) {
  const item = itemById(id);
  const fixtures = S.server.fixtures[id] || [];
  const body = [
    el("p", { text: isPublished(id) ? "Saved plans keep its items but hide them; plans imported from a file drop them. Re-adding the same id brings saved ones back." : "It isn't published yet, so nothing refers to it." }),
    fixtures.length ? el("p", { text: `Test and debug fixture plans that place it: ${fixtures.join(", ")}.` }) : null,
    entryOf(id) && entryOf(id).source === "glb" ? el("p", { text: "Its GLB in design/models goes too, when you publish." }) : null,
  ];
  const answer = await dialog({ title: `Delete ${item.name || id}?`, body, actions: [["Cancel", "cancel", "ghost"], ["Delete", "delete", "danger"]] });
  if (answer !== "delete") return;
  const list = items();
  const at = list.indexOf(item);
  list.splice(at, 1);
  delete S.sources.models[id];
  delete S.uploads[id];
  delete S.builds[id];
  S.selected = (list[at] || list[at - 1] || {}).id || null;
  scheduleSave();
  renderItems();
  renderPanel();
  showModel();
  if (S.selected && entryOf(S.selected) && !S.builds[S.selected]) build(S.selected);
}

async function publish(force = false) {
  await save();
  if (!draftChanged() && !force) {
    await dialog({ title: "Nothing to publish", body: [el("p", { text: "The draft is the same as the published catalog." })], actions: [["OK", "ok", "primary"]] });
    return;
  }
  const errors = S.problems.filter((p) => p.level === "error");
  if (errors.length) {
    S.tab = "checks";
    renderPanel();
    return;
  }
  const answer = force ? "publish" : await dialog({
    title: "Publish the draft?",
    body: [el("p", { text: "This writes catalog.json, design/models/sources.json, the imported GLBs and the app's models, textures and thumbnails. Changed models rebuild first; nothing is written if any check fails." })],
    actions: [["Cancel", "cancel", "ghost"], ["Publish", "publish", "primary"]],
  });
  if (answer !== "publish") return;
  $("publish").disabled = true;
  renderStatus("publishing");
  try {
    const result = await api("POST", "/api/publish", { force });
    await reload();
    const body = [
      el("p", { text: result.rebuilt.length ? `Rebuilt: ${result.rebuilt.join(", ")}.` : "No model needed rebuilding." }),
      result.log.length ? el("div", { class: "diff", text: result.log.join("\n") }) : null,
      el("p", { text: "Next: build the APK and check it on the emulator (docs/maintenance.md)." }),
    ];
    if (result.contentPassNeeded) {
      body.push(el("p", { text: `The catalog now differs from PRD §6.3 in ${result.differences.length} places, so the release checks need a content pass recorded for it.` }));
      const next = await dialog({ title: "Published", body, actions: [["Later", "later", "ghost"], ["Record a content pass", "pass", "primary"]] });
      if (next === "pass") await contentPass();
    } else {
      await dialog({ title: "Published", body, actions: [["OK", "ok", "primary"]] });
    }
  } catch (error) {
    if (error.status === 409) {
      const next = await dialog({
        title: "The files changed on disk",
        body: [el("p", { text: "catalog.json or design/models/sources.json changed since this draft started (a git pull, or another edit). Publishing now overwrites them with the draft." })],
        actions: [["Cancel", "cancel", "ghost"], ["Discard the draft", "discard", "ghost"], ["Publish anyway", "force", "danger"]],
      });
      if (next === "force") return publish(true);
      if (next === "discard") return discard(true);
    } else if (error.status === 422) {
      S.problems = [...error.problems, ...S.problems.filter((p) => p.level !== "error")];
      S.tab = "checks";
      renderPanel();
      renderChecksCount();
    } else {
      await dialog({ title: "Publish failed", body: [el("p", { text: error.message })], actions: [["OK", "ok", "primary"]] });
    }
  } finally {
    $("publish").disabled = false;
    renderStatus();
  }
}

async function contentPass() {
  let preview;
  try {
    preview = await api("GET", "/api/content-pass");
  } catch (error) {
    await dialog({ title: "Content pass", body: [el("p", { text: error.message })], actions: [["OK", "ok", "primary"]] });
    return;
  }
  if (preview.recorded) {
    await dialog({ title: "Already recorded", body: [el("p", { text: `docs/PROGRESS.md records this catalog's content pass (${preview.recorded}).` })], actions: [["OK", "ok", "primary"]] });
    return;
  }
  const note = el("textarea", { placeholder: "What changed and why, for example: new coop and shed models from the studio; 2027 prices.", "aria-label": "Note" });
  const answer = await dialog({
    title: "Record a content pass",
    body: [
      el("p", { text: "This appends a line to docs/PROGRESS.md recording the published catalog.json by its SHA-256, so the release checks accept its differences from PRD §6.3." }),
      el("label", { class: "field" }, el("span", { text: "Note" }), note),
      preview.differences.length ? el("div", { class: "diff", text: preview.differences.join("\n") }) : el("p", { text: "It matches §6.3; a record isn't needed." }),
    ],
    actions: [["Cancel", "cancel", "ghost"], ["Record", "record", "primary"]],
  });
  if (answer !== "record") return;
  try {
    const result = await api("POST", "/api/content-pass", { note: note.value });
    await reload();
    await dialog({ title: "Recorded", body: [el("p", { text: "docs/PROGRESS.md now holds:" }), el("div", { class: "diff", text: result.line })], actions: [["OK", "ok", "primary"]] });
  } catch (error) {
    await dialog({ title: "Not recorded", body: [el("p", { text: error.message })], actions: [["OK", "ok", "primary"]] });
  }
}

async function discard(confirmed = false) {
  if (!confirmed) {
    const answer = await dialog({ title: "Discard the draft?", body: [el("p", { text: "Every change since the last Publish goes, and the page shows the files as they are on disk." })], actions: [["Cancel", "cancel", "ghost"], ["Discard", "discard", "danger"]] });
    if (answer !== "discard") return;
  }
  clearTimeout(saveTimer);
  S.dirty = false;
  await saveChain;
  await api("POST", "/api/discard");
  S.builds = {};
  S.buildErrors = {};
  await reload();
}

/** A modal dialog; resolves with the value of the button that closed it. */
function dialog({ title, body, actions }) {
  const box = $("dialog");
  $("dialog-title").textContent = title;
  $("dialog-body").replaceChildren(...body.filter(Boolean));
  $("dialog-actions").replaceChildren(...actions.map(([label, value, kind]) => el("button", { type: "submit", value, class: kind || "", text: label })));
  return new Promise((resolve) => {
    box.addEventListener("close", () => resolve(box.returnValue || "cancel"), { once: true });
    box.returnValue = "";
    box.showModal();
    const primary = box.querySelector(".dialog-actions .primary, .dialog-actions .danger");
    const first = box.querySelector("#dialog-body input, #dialog-body textarea");
    (first || primary)?.focus();
  });
}

// Status.

function renderStatus(activity) {
  const status = $("status");
  let dot = "ok";
  let text = "Matches the published catalog";
  if (activity === "publishing") {
    dot = "changed";
    text = "Publishing…";
  } else if (S.saveError) {
    dot = "error";
    text = `Not saved: ${S.saveError}`;
  } else if (activity === "saving" || S.dirty) {
    dot = "changed";
    text = "Saving the draft…";
  } else if (draftChanged()) {
    const errors = S.problems.filter((p) => p.level === "error").length;
    dot = errors ? "error" : "changed";
    text = `Draft saved, not published${errors ? ` · ${errors} problems to fix` : ""}`;
  }
  status.replaceChildren(el("span", { class: `dot ${dot}` }), text);
  const banner = $("banner");
  banner.hidden = !S.server.diskChanged;
  banner.textContent = S.server.diskChanged
    ? "catalog.json or design/models/sources.json changed on disk since this draft started. Discard the draft to load them, or Publish to overwrite them."
    : "";
}

async function reload() {
  const state = await api("GET", "/api/state");
  S.server = state;
  S.revision = state.revision;
  S.catalog = state.draft.catalog;
  S.sources = state.draft.sources;
  S.uploads = state.draft.uploads;
  S.problems = state.problems;
  S.differences = state.prd.differences;
  if (!S.selected || !itemById(S.selected)) S.selected = items()[0]?.id || null;
  renderItems();
  renderPanel();
  renderStatus();
  renderChecksCount();
  showModel();
  if (S.selected && entryOf(S.selected)) build(S.selected);
}

async function main() {
  viewer = new Viewer($("viewer"));
  for (const tab of document.querySelectorAll(".tabs [data-tab]")) {
    tab.addEventListener("click", () => {
      S.tab = tab.dataset.tab;
      renderPanel();
    });
  }
  $("add-item").addEventListener("click", addItem);
  $("publish").addEventListener("click", () => publish());
  $("discard").addEventListener("click", () => discard());
  $("lit").addEventListener("change", (e) => viewer.setLit(e.target.checked));
  $("show-box").addEventListener("change", (e) => viewer.setOverlay("box", e.target.checked));
  $("show-person").addEventListener("change", (e) => viewer.setOverlay("person", e.target.checked));
  $("show-grid").addEventListener("change", (e) => viewer.setOverlay("grid", e.target.checked));
  $("reframe").addEventListener("click", () => viewer.frameModel());
  window.addEventListener("beforeunload", (event) => {
    if (S.dirty) {
      save();
      event.preventDefault();
    }
  });
  try {
    await reload();
  } catch (error) {
    $("status").textContent = `The editor couldn't load: ${error.message}`;
  }
}

main();
