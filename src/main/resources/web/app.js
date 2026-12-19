let state = {
  report: null,
  classes: [],
  sevFilter: "ALL",
  selectedClassIdx: 0,
  selectedMethodIdx: 0
};

document.addEventListener("DOMContentLoaded", async () => {
  bindTabs();
  bindFilters();
  bindSearch();
  bindExport();
  bindUpload();

  const res = await fetch("/api/demo");
  const data = await res.json();
  state.report = data.report;
  state.classes = data.classes || [];
  renderAll();
});

function bindTabs() {
  document.querySelectorAll(".tab").forEach(btn => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".tab").forEach(t => t.classList.remove("active"));
      document.querySelectorAll(".panel").forEach(p => p.classList.remove("active"));
      btn.classList.add("active");
      document.getElementById("tab-" + btn.dataset.tab).classList.add("active");
    });
  });
}

function bindFilters() {
  document.querySelectorAll(".chip").forEach(chip => {
    chip.addEventListener("click", () => {
      document.querySelectorAll(".chip").forEach(c => c.classList.remove("active"));
      chip.classList.add("active");
      state.sevFilter = chip.dataset.sev;
      renderChangesTable();
    });
  });
}

function bindSearch() {
  document.getElementById("diff-search").addEventListener("input", e => {
    renderDiffCards(e.target.value.trim().toLowerCase());
  });
}

function bindExport() {
  document.getElementById("export-json-btn").addEventListener("click", () => {
    if (!state.report) return;
    const blob = new Blob([JSON.stringify(state.report, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "classprobe-report.json";
    a.click();
    URL.revokeObjectURL(url);
  });
}

function bindUpload() {
  const input = document.getElementById("class-file-input");
  input.addEventListener("change", async () => {
    const file = input.files?.[0];
    if (!file) return;
    const out = document.getElementById("upload-result");
    out.innerHTML = `<p class="muted">Parsing ${escapeHtml(file.name)}...</p>`;
    const buf = await file.arrayBuffer();
    const res = await fetch("/api/inspect", { method: "POST", body: buf });
    const data = await res.json();
    if (!res.ok) {
      out.innerHTML = `<div class="diff-item"><span class="badge BREAKING">ERROR</span> ${escapeHtml(data.error)}</div>`;
      return;
    }
    state.classes.unshift(data);
    state.selectedClassIdx = 0;
    state.selectedMethodIdx = 0;
    renderBytecodeTab();
    out.innerHTML = `
      <div class="diff-item">
        <div class="diff-item-top">
          <strong class="mono">${escapeHtml(data.className)}</strong>
          <span class="badge ADDITION">${escapeHtml(data.javaRelease)}</span>
        </div>
        <p class="muted">Constant pool: ${data.constantPoolSize} entries · Fields: ${data.fields.length} · Methods: ${data.methods.length} · Bytecode: ${data.totalBytecodeSize} B</p>
      </div>`;
  });
}

function renderAll() {
  const r = state.report;
  document.getElementById("baseline-label").textContent = r.baselineLabel;
  document.getElementById("target-label").textContent = r.targetLabel;
  document.getElementById("kpi-score").textContent = `${r.compatibilityScore}/100`;
  const bar = document.getElementById("kpi-score-bar");
  bar.style.width = `${r.compatibilityScore}%`;
  bar.style.background = r.compatibilityScore >= 85 ? "var(--success)" : r.compatibilityScore >= 50 ? "var(--warn)" : "var(--danger)";

  document.getElementById("kpi-bump").textContent = r.recommendedBump;
  document.getElementById("kpi-breaking").textContent = r.breakingCount;
  document.getElementById("kpi-warnings").textContent = `${r.warningCount} warnings`;
  document.getElementById("kpi-additions").textContent = r.additionCount;
  document.getElementById("kpi-info").textContent = `${r.infoCount} bytecode notes`;
  const sign = r.totalBytecodeDelta >= 0 ? "+" : "";
  document.getElementById("kpi-delta").textContent = `${sign}${r.totalBytecodeDelta} B`;
  document.getElementById("kpi-bc-sizes").textContent = `${r.totalBeforeBytecode} B → ${r.totalAfterBytecode} B`;

  renderClassSummaries();
  renderSeverityChart();
  renderChangesTable();
  renderDiffCards("");
  renderBytecodeTab();
}

function renderClassSummaries() {
  const el = document.getElementById("class-summary-list");
  el.innerHTML = state.report.classSummaries.map(s => {
    const sign = s.bytecodeDelta >= 0 ? "+" : "";
    return `
      <div class="summary-row">
        <div>
          <div class="summary-name">${escapeHtml(s.className)}</div>
          <div class="muted">Methods: ${s.beforeMethods}→${s.afterMethods} · Fields: ${s.beforeFields}→${s.afterFields} · Bytecode Δ: ${sign}${s.bytecodeDelta} B</div>
        </div>
        <div class="summary-stats">
          <span class="badge ${s.status}">${s.status}</span>
        </div>
      </div>`;
  }).join("");
}

function renderSeverityChart() {
  const r = state.report;
  const rows = [
    { label: "BREAKING", count: r.breakingCount, color: "var(--danger)" },
    { label: "WARNING", count: r.warningCount, color: "var(--warn)" },
    { label: "ADDITION", count: r.additionCount, color: "var(--success)" },
    { label: "INFO", count: r.infoCount, color: "var(--info)" }
  ];
  const max = Math.max(1, ...rows.map(x => x.count));
  document.getElementById("severity-chart").innerHTML = rows.map(row => `
    <div class="chart-row">
      <span class="mono muted">${row.label}</span>
      <div class="chart-track">
        <div class="chart-fill" style="width:${(row.count / max) * 100}%;background:${row.color}"></div>
      </div>
      <strong class="mono">${row.count}</strong>
    </div>`).join("");
}

function renderChangesTable() {
  const filtered = state.sevFilter === "ALL"
    ? state.report.changes
    : state.report.changes.filter(c => c.severity === state.sevFilter);

  document.getElementById("changes-tbody").innerHTML = filtered.map(c => `
    <tr>
      <td class="mono muted">${escapeHtml(c.id)}</td>
      <td><span class="badge ${c.severity}">${c.severity}</span></td>
      <td class="mono">${escapeHtml(c.className.split(".").pop())}</td>
      <td class="mono">${escapeHtml(c.member)}</td>
      <td class="mono muted">${escapeHtml(c.category)}</td>
      <td>${escapeHtml(c.message)}</td>
    </tr>`).join("");
}

function renderDiffCards(query) {
  const list = state.report.changes.filter(c =>
    !query ||
    c.className.toLowerCase().includes(query) ||
    c.member.toLowerCase().includes(query) ||
    c.category.toLowerCase().includes(query) ||
    c.message.toLowerCase().includes(query)
  );
  document.getElementById("diff-cards").innerHTML = list.map(c => `
    <div class="diff-item">
      <div class="diff-item-top">
        <span class="mono"><strong>${escapeHtml(c.className)}</strong> :: ${escapeHtml(c.member)}</span>
        <span class="badge ${c.severity}">${c.severity} · ${escapeHtml(c.category)}</span>
      </div>
      <div class="muted">${escapeHtml(c.message)}</div>
      <div class="diff-before-after">
        <div class="diff-box old">- ${escapeHtml(c.before || "(none)")}</div>
        <div class="diff-box new">+ ${escapeHtml(c.after || "(none)")}</div>
      </div>
    </div>`).join("");
}

function renderBytecodeTab() {
  const classListEl = document.getElementById("bc-class-list");
  classListEl.innerHTML = state.classes.map((c, idx) => `
    <button class="bc-item ${idx === state.selectedClassIdx ? "active" : ""}" data-idx="${idx}">
      ${escapeHtml(c.simpleName)} <span class="muted">(${escapeHtml(c.javaRelease)})</span>
    </button>`).join("");
  classListEl.querySelectorAll(".bc-item").forEach(btn => {
    btn.addEventListener("click", () => {
      state.selectedClassIdx = Number(btn.dataset.idx);
      state.selectedMethodIdx = 0;
      renderBytecodeTab();
    });
  });

  const cls = state.classes[state.selectedClassIdx];
  if (!cls) return;

  const methodListEl = document.getElementById("bc-method-list");
  methodListEl.innerHTML = cls.methods.map((m, idx) => `
    <button class="bc-item ${idx === state.selectedMethodIdx ? "active" : ""}" data-idx="${idx}">
      ${escapeHtml(m.name)}${m.code ? ` (${m.code.codeLength} B)` : " (abstract)"}
    </button>`).join("");
  methodListEl.querySelectorAll(".bc-item").forEach(btn => {
    btn.addEventListener("click", () => {
      state.selectedMethodIdx = Number(btn.dataset.idx);
      renderBytecodeTab();
    });
  });

  const m = cls.methods[state.selectedMethodIdx];
  document.getElementById("bc-title").textContent = m ? m.readableSignature : cls.className;
  document.getElementById("bc-meta").textContent = `${cls.className} · CP: ${cls.constantPoolSize} · ${cls.javaRelease}`;
  const badges = m?.code
    ? `<span class="badge INFO">stack=${m.code.maxStack}</span><span class="badge INFO">locals=${m.code.maxLocals}</span><span class="badge ADDITION">${m.code.codeLength} B</span>`
    : `<span class="badge WARNING">abstract</span>`;
  document.getElementById("bc-badges").innerHTML = badges;

  const instructions = m?.code?.instructions || [];
  document.getElementById("bc-tbody").innerHTML = instructions.length
    ? instructions.map(ins => `
      <tr>
        <td class="muted">${ins.offset}</td>
        <td class="muted">0x${ins.opcode.toString(16).padStart(2, "0")}</td>
        <td class="op">${escapeHtml(ins.mnemonic)}</td>
        <td>${escapeHtml(ins.operand)}</td>
        <td class="comment">${escapeHtml(ins.comment)}</td>
      </tr>`).join("")
    : `<tr><td colspan="5" class="muted">No bytecode instructions available for this method.</td></tr>`;
}

function escapeHtml(str) {
  return String(str)
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}
