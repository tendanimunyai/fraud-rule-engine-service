const form = document.querySelector("#transaction-form");
const attributes = document.querySelector("#attributes");
const addAttributeButton = document.querySelector("#add-attribute");
const submitButton = document.querySelector("#submit-button");
const formMessage = document.querySelector("#form-message");
const emptyResult = document.querySelector("#empty-result");
const result = document.querySelector("#result");
const transactionWorkspace = document.querySelector("#transaction-workspace");
const transactionExamples = document.querySelector("#transaction-examples");
const rulesWorkspace = document.querySelector("#rules-workspace");
const ruleForm = document.querySelector("#rule-form");
const conditions = document.querySelector("#conditions");
const addConditionButton = document.querySelector("#add-condition");
const cancelRuleEditButton = document.querySelector("#cancel-rule-edit");
const saveRuleButton = document.querySelector("#save-rule");
const ruleFormHeading = document.querySelector("#rule-form-heading");
const ruleMessage = document.querySelector("#rule-message");
const rulesLoading = document.querySelector("#rules-loading");
const rulesList = document.querySelector("#rules-list");
let editingRuleId = null;

const examples = {
  "high-value": {
    externalTransactionId: "high-value-1001",
    customerId: "customer-42",
    category: "CARD_PAYMENT",
    amount: "15000.00",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Example Merchant",
    attributes: { deviceRiskScore: "82", channel: "MOBILE_APP" },
  },
  cash: {
    externalTransactionId: "cash-1001",
    customerId: "customer-77",
    category: "CASH_WITHDRAWAL",
    amount: "2500.00",
    currency: "ZAR",
    countryCode: "IR",
    merchantName: "ATM 24",
    attributes: { channel: "ATM" },
  },
  normal: {
    externalTransactionId: "normal-1001",
    customerId: "customer-10",
    category: "CARD_PAYMENT",
    amount: "125.50",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Corner Cafe",
    attributes: { channel: "POS" },
  },
};

function localDateTimeNow() {
  const now = new Date();
  now.setSeconds(0, 0);
  const offset = now.getTimezoneOffset() * 60_000;
  return new Date(now - offset).toISOString().slice(0, 16);
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

function addAttribute(key = "", value = "") {
  const row = document.createElement("div");
  row.className = "attribute-row";
  row.innerHTML = `
    <input class="attribute-key" maxlength="100" placeholder="Attribute name" value="${escapeHtml(key)}" aria-label="Attribute name" />
    <input class="attribute-value" maxlength="1000" placeholder="Value" value="${escapeHtml(value)}" aria-label="Attribute value" />
    <button class="remove-attribute" type="button">Remove</button>`;
  row.querySelector(".remove-attribute").addEventListener("click", () => row.remove());
  attributes.append(row);
}

function setMessage(message = "", isError = false) {
  formMessage.textContent = message;
  formMessage.classList.toggle("error", isError);
}

function collectAttributes() {
  const values = {};
  attributes.querySelectorAll(".attribute-row").forEach((row) => {
    const key = row.querySelector(".attribute-key").value.trim();
    const value = row.querySelector(".attribute-value").value.trim();
    if (key && value) values[key] = value;
  });
  return values;
}

function loadExample(example) {
  const sample = examples[example];
  Object.entries(sample).forEach(([key, value]) => {
    if (key === "attributes") return;
    form.elements[key].value = value;
  });
  form.elements.occurredAt.value = localDateTimeNow();
  attributes.replaceChildren();
  Object.entries(sample.attributes).forEach(([key, value]) => addAttribute(key, value));
  setMessage("Example loaded. Each submission needs a unique external transaction ID.");
}

function formatDate(value) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "medium" }).format(new Date(value));
}

function renderAssessment(assessment) {
  const flagged = assessment.fraudFlag;
  const rules = assessment.ruleEvaluations
    .map(
      (rule) => `
        <article class="rule-item">
          <div class="rule-top">
            <span class="rule-code">${escapeHtml(rule.ruleCode)}</span>
            <span class="rule-status ${rule.triggered ? "matched" : "not-matched"}">${rule.triggered ? "MATCHED" : "NOT MATCHED"}</span>
          </div>
          ${rule.reason ? `<p class="rule-reason">${escapeHtml(rule.reason)}</p>` : ""}
        </article>`,
    )
    .join("");
  const audits = assessment.auditTrail
    .map(
      (audit) => `
        <article class="audit-item">
          <div class="audit-top">
            <span class="audit-action">${escapeHtml(audit.action)}</span>
            <time class="audit-time">${escapeHtml(formatDate(audit.createdAt))}</time>
          </div>
          <p class="audit-details">${escapeHtml(audit.details)}</p>
        </article>`,
    )
    .join("");

  emptyResult.classList.add("hidden");
  result.classList.remove("hidden");
  result.innerHTML = `
    <div class="decision ${flagged ? "flagged" : "clear"}">
      <div><strong>${flagged ? "Fraud review required" : "No fraud indicators"}</strong><small>${flagged ? "At least one rule was triggered." : "No active rules were triggered."}</small></div>
      <span class="decision-tag">${flagged ? "FLAGGED" : "CLEAR"}</span>
    </div>
    <section class="response-section"><h3>Rule evaluations</h3><div class="rule-list">${rules || "No active rules were evaluated."}</div></section>
    <section class="response-section"><h3>Audit trail</h3><div class="audit-list">${audits || "No audit entries."}</div></section>
    <p class="request-id">Transaction ID: ${escapeHtml(assessment.id)}</p>`;
}

function renderError(message) {
  emptyResult.classList.add("hidden");
  result.classList.remove("hidden");
  result.innerHTML = `<div class="error-card"><h3>Transaction was not assessed</h3><p>${escapeHtml(message)}</p></div>`;
}

function setRuleMessage(message = "", isError = false) {
  ruleMessage.textContent = message;
  ruleMessage.classList.toggle("error", isError);
}

function updateConditionLabels() {
  conditions.querySelectorAll(".condition-row").forEach((row, index) => {
    row.querySelector(".condition-number").textContent = `Condition ${index + 1}`;
  });
}

function addCondition(condition = {}) {
  const row = document.createElement("article");
  row.className = "condition-row";
  row.innerHTML = `
    <div class="condition-header"><span class="condition-number"></span><button class="text-button remove-condition" type="button">Remove</button></div>
    <div class="condition-fields">
      <label>Field
        <select class="condition-field" required>
          <option value="AMOUNT">Amount</option>
          <option value="COUNTRY_CODE">Country code</option>
          <option value="CATEGORY">Category</option>
          <option value="CURRENCY">Currency</option>
          <option value="MERCHANT_NAME">Merchant name</option>
          <option value="CUSTOMER_ID">Customer ID</option>
          <option value="ATTRIBUTE">Dynamic attribute</option>
        </select>
      </label>
      <label>Operator
        <select class="condition-operator" required>
          <option value="EQUALS">Equals</option>
          <option value="IN">In list</option>
          <option value="GREATER_THAN">Greater than</option>
          <option value="GREATER_THAN_OR_EQUAL">Greater than or equal</option>
          <option value="LESS_THAN">Less than</option>
          <option value="LESS_THAN_OR_EQUAL">Less than or equal</option>
          <option value="CONTAINS">Contains</option>
        </select>
      </label>
      <label>Attribute key <span class="attribute-key-note">(for dynamic attributes)</span>
        <input class="condition-attribute-key" maxlength="100" placeholder="deviceRiskScore" />
      </label>
      <label>Comparison value <span aria-hidden="true">*</span>
        <input class="condition-value" maxlength="500" required placeholder="5000" />
      </label>
    </div>`;
  row.querySelector(".condition-field").value = condition.field || "AMOUNT";
  row.querySelector(".condition-operator").value = condition.operator || "EQUALS";
  row.querySelector(".condition-attribute-key").value = condition.attributeKey || "";
  row.querySelector(".condition-value").value = condition.comparisonValue || "";
  row.querySelector(".remove-condition").addEventListener("click", () => {
    row.remove();
    updateConditionLabels();
  });
  conditions.append(row);
  updateConditionLabels();
}

function resetRuleEditor() {
  editingRuleId = null;
  ruleForm.reset();
  ruleForm.elements.code.disabled = false;
  ruleForm.elements.active.checked = true;
  conditions.replaceChildren();
  addCondition();
  ruleFormHeading.textContent = "New rule";
  saveRuleButton.textContent = "Create rule";
  cancelRuleEditButton.classList.add("hidden");
  setRuleMessage();
}

function renderRules(rules) {
  rulesLoading.classList.add("hidden");
  rulesList.classList.remove("hidden");
  if (!rules.length) {
    rulesList.innerHTML = `<div class="empty-state"><div class="empty-icon" aria-hidden="true">+</div><p>No rules exist yet. Create the first rule using the editor.</p></div>`;
    return;
  }
  rulesList.innerHTML = rules
    .map(
      (rule) => `
        <article class="rule-card">
          <div class="rule-card-heading">
            <div><p class="rule-card-code">${escapeHtml(rule.code)}</p><p class="rule-card-name">${escapeHtml(rule.name)}</p></div>
            <span class="rule-active ${rule.active ? "active" : "inactive"}">${rule.active ? "ACTIVE" : "INACTIVE"}</span>
          </div>
          <div class="condition-summary">${rule.conditions.map((condition) => `<span class="condition-chip">${escapeHtml(condition.field)} ${escapeHtml(condition.operator)} ${escapeHtml(condition.comparisonValue)}</span>`).join("")}</div>
          <div class="rule-card-actions"><span class="rule-condition-count">${rule.conditions.length} condition${rule.conditions.length === 1 ? "" : "s"}</span><button class="secondary-button edit-rule" type="button" data-rule-id="${escapeHtml(rule.id)}">Edit</button></div>
        </article>`,
    )
    .join("");
  rulesList.querySelectorAll(".edit-rule").forEach((button) => {
    button.addEventListener("click", () => {
      const rule = rules.find((item) => item.id === button.dataset.ruleId);
      if (rule) editRule(rule);
    });
  });
}

async function loadRules() {
  rulesLoading.classList.remove("hidden");
  rulesList.classList.add("hidden");
  rulesLoading.innerHTML = `<div class="empty-icon" aria-hidden="true">…</div><p>Loading rules…</p>`;
  try {
    const response = await fetch("/api/v1/fraud-rules");
    const body = await response.json();
    if (!response.ok) throw new Error(body.message || "Unable to load fraud rules.");
    renderRules(body);
  } catch (error) {
    rulesLoading.innerHTML = `<div class="error-card"><h3>Rules are unavailable</h3><p>${escapeHtml(error.message)}</p></div>`;
  }
}

function editRule(rule) {
  editingRuleId = rule.id;
  ruleForm.elements.code.value = rule.code;
  ruleForm.elements.code.disabled = true;
  ruleForm.elements.name.value = rule.name;
  ruleForm.elements.reasonTemplate.value = rule.reasonTemplate;
  ruleForm.elements.active.checked = rule.active;
  conditions.replaceChildren();
  rule.conditions.forEach(addCondition);
  ruleFormHeading.textContent = `Edit ${rule.code}`;
  saveRuleButton.textContent = "Save changes";
  cancelRuleEditButton.classList.remove("hidden");
  setRuleMessage("Editing an existing rule.");
  window.scrollTo({ top: rulesWorkspace.offsetTop - 16, behavior: "smooth" });
}

function showView(view) {
  const rulesView = view === "rules";
  transactionWorkspace.classList.toggle("hidden", rulesView);
  transactionExamples.classList.toggle("hidden", rulesView);
  rulesWorkspace.classList.toggle("hidden", !rulesView);
  document.querySelectorAll("[data-view]").forEach((button) => {
    button.classList.toggle("active", button.dataset.view === view);
  });
  if (rulesView) loadRules();
}

form.elements.occurredAt.value = localDateTimeNow();
addAttribute("deviceRiskScore", "82");
addAttributeButton.addEventListener("click", () => addAttribute());
document.querySelectorAll("[data-example]").forEach((button) => {
  button.addEventListener("click", () => loadExample(button.dataset.example));
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  if (!form.reportValidity()) return;

  const data = new FormData(form);
  const occurredAt = new Date(data.get("occurredAt"));
  const payload = {
    externalTransactionId: data.get("externalTransactionId").trim(),
    customerId: data.get("customerId").trim(),
    category: data.get("category"),
    amount: Number(data.get("amount")),
    currency: data.get("currency").trim().toUpperCase(),
    merchantName: data.get("merchantName").trim() || null,
    countryCode: data.get("countryCode").trim().toUpperCase(),
    occurredAt: occurredAt.toISOString(),
    attributes: collectAttributes(),
  };

  submitButton.disabled = true;
  setMessage("Assessing transaction…");
  try {
    const response = await fetch("/api/v1/transactions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const body = await response.json();
    if (!response.ok) throw new Error(body.message || "The service could not process this transaction.");
    renderAssessment(body);
    setMessage("Assessment completed.");
  } catch (error) {
    renderError(error.message);
    setMessage(error.message, true);
  } finally {
    submitButton.disabled = false;
  }
});

addConditionButton.addEventListener("click", () => addCondition());
cancelRuleEditButton.addEventListener("click", resetRuleEditor);
document.querySelector("#refresh-rules").addEventListener("click", loadRules);
document.querySelectorAll("[data-view]").forEach((button) => {
  button.addEventListener("click", () => showView(button.dataset.view));
});

ruleForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  if (!ruleForm.reportValidity()) return;

  const ruleConditions = [...conditions.querySelectorAll(".condition-row")].map((row, position) => ({
    position,
    field: row.querySelector(".condition-field").value,
    attributeKey: row.querySelector(".condition-attribute-key").value.trim() || null,
    operator: row.querySelector(".condition-operator").value,
    comparisonValue: row.querySelector(".condition-value").value.trim(),
  }));
  if (!ruleConditions.length) {
    setRuleMessage("Add at least one condition.", true);
    return;
  }

  const payload = {
    code: ruleForm.elements.code.value.trim(),
    name: ruleForm.elements.name.value.trim(),
    reasonTemplate: ruleForm.elements.reasonTemplate.value.trim(),
    active: ruleForm.elements.active.checked,
    conditions: ruleConditions,
  };
  const editing = Boolean(editingRuleId);
  saveRuleButton.disabled = true;
  setRuleMessage(editing ? "Saving changes…" : "Creating rule…");
  try {
    const response = await fetch(editing ? `/api/v1/fraud-rules/${editingRuleId}` : "/api/v1/fraud-rules", {
      method: editing ? "PUT" : "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    });
    const body = await response.json();
    if (!response.ok) throw new Error(body.message || "The rule could not be saved.");
    resetRuleEditor();
    setRuleMessage(editing ? "Rule updated." : "Rule created.");
    await loadRules();
  } catch (error) {
    setRuleMessage(error.message, true);
  } finally {
    saveRuleButton.disabled = false;
  }
});

resetRuleEditor();
