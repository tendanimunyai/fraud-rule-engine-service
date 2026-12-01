
const transactionForm = document.querySelector("#transaction-form");
const attributeRows = document.querySelector("#attributes");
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

const transactionScenarios = {
  "high-value": {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789001",
    category: "CARD_PAYMENT",
    amount: "15000.00",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Example Merchant",
    attributes: { deviceRiskScore: "82", channel: "MOBILE_APP" },
  },
  cash: {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789002",
    category: "CASH_WITHDRAWAL",
    amount: "2500.00",
    currency: "ZAR",
    countryCode: "IR",
    merchantName: "ATM 24",
    attributes: { channel: "ATM" },
  },
  normal: {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789003",
    category: "CARD_PAYMENT",
    amount: "125.50",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Corner Cafe",
    attributes: { channel: "POS" },
  },
  threshold: {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789001",
    category: "CARD_PAYMENT",
    amount: "10000.00",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Example Merchant",
    attributes: {},
  },
  "below-threshold": {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789001",
    category: "CARD_PAYMENT",
    amount: "9999.99",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Example Merchant",
    attributes: {},
  },
  "risk-country": {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789004",
    category: "CARD_PAYMENT",
    amount: "125.50",
    currency: "ZAR",
    countryCode: "IR",
    merchantName: "Travel Merchant",
    attributes: {},
  },
  transfer: {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789005",
    category: "TRANSFER",
    amount: "750.00",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "",
    attributes: { channel: "ONLINE" },
  },
  device: {
    customerId: "a1b2c3d4-1111-4abc-8def-123456789006",
    category: "CARD_PAYMENT",
    amount: "125.50",
    currency: "ZAR",
    countryCode: "ZA",
    merchantName: "Online Store",
    attributes: { deviceRiskScore: "95", channel: "MOBILE_APP" },
  },
};

// These examples work with the matching scenarios in the transaction tester.
const ruleExamples = {
  device: {
    code: "DEMO_DEVICE_RISK",
    name: "High device risk score",
    conditions: [{ field: "ATTRIBUTE", attributeKey: "deviceRiskScore", operator: "GREATER_THAN_OR_EQUAL", comparisonValue: "80" }],
  },
  card: {
    code: "DEMO_LARGE_CARD",
    name: "Large card payment",
    conditions: [
      { field: "CATEGORY", operator: "EQUALS", comparisonValue: "CARD_PAYMENT" },
      { field: "AMOUNT", operator: "GREATER_THAN_OR_EQUAL", comparisonValue: "10000" },
    ],
  },
  transfer: {
    code: "DEMO_LARGE_TRANSFER",
    name: "Large transfer",
    conditions: [
      { field: "CATEGORY", operator: "EQUALS", comparisonValue: "TRANSFER" },
      { field: "AMOUNT", operator: "GREATER_THAN_OR_EQUAL", comparisonValue: "700" },
    ],
  },
  merchant: {
    code: "DEMO_MERCHANT",
    name: "Online store payment",
    conditions: [{ field: "MERCHANT_NAME", operator: "CONTAINS", comparisonValue: "Online Store" }],
  },
  mobile: {
    code: "DEMO_MOBILE_PAYMENT",
    name: "High-value mobile payment",
    conditions: [
      { field: "ATTRIBUTE", attributeKey: "channel", operator: "EQUALS", comparisonValue: "MOBILE_APP" },
      { field: "AMOUNT", operator: "GREATER_THAN_OR_EQUAL", comparisonValue: "10000" },
    ],
  },
};

// The datetime-local input expects local wall time without a UTC offset.
function localDateTimeNow() {
  const now = new Date();
  now.setSeconds(0, 0);
  const offset = now.getTimezoneOffset() * 60_000;
  return new Date(now - offset).toISOString().slice(0, 16);
}

// Escape API and user values before inserting them into HTML templates.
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
  attributeRows.append(row);
}

function setMessage(message = "", isError = false) {
  formMessage.textContent = message;
  formMessage.classList.toggle("error", isError);
}

function collectAttributes() {
  const values = {};
  attributeRows.querySelectorAll(".attribute-row").forEach((row) => {
    const key = row.querySelector(".attribute-key").value.trim();
    const value = row.querySelector(".attribute-value").value.trim();
    if (key && value) values[key] = value;
  });
  return values;
}

// Give each example submission a fresh external ID so it creates a new assessment.
function loadExample(scenarioName) {
  const scenario = transactionScenarios[scenarioName];
  if (!scenario) return;

  const { attributes: scenarioAttributes, ...transactionFields } = scenario;
  Object.entries(transactionFields).forEach(([fieldName, fieldValue]) => {
    transactionForm.elements[fieldName].value = fieldValue;
  });
  const uniqueSuffix = globalThis.crypto?.randomUUID?.()
    || `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}-${Math.random().toString(36).slice(2)}`;
  transactionForm.elements.externalTransactionId.value = `test-${scenarioName}-${uniqueSuffix}`;
  transactionForm.elements.occurredAt.value = localDateTimeNow();
  attributeRows.replaceChildren();
  Object.entries(scenarioAttributes).forEach(([key, value]) => addAttribute(key, value));
  setMessage("Test request generated with a new ID. Review the details, then assess it.");
}

function formatDate(value) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "medium" }).format(new Date(value));
}

const conditionLabels = {
  AMOUNT: "Amount",
  COUNTRY_CODE: "Country",
  CATEGORY: "Transaction category",
  CURRENCY: "Currency",
  MERCHANT_NAME: "Merchant",
  CUSTOMER_ID: "Customer ID",
  CUSTOMER_PREVIOUS_TRANSACTION_COUNT: "Earlier customer transactions",
};

const operatorLabels = {
  EQUALS: "equals", IN: "is one of", CONTAINS: "contains", GREATER_THAN: "is greater than",
  GREATER_THAN_OR_EQUAL: "is at least", LESS_THAN: "is less than", LESS_THAN_OR_EQUAL: "is at most",
};

// Recover the value used for the assessment, including the recorded history count.
function conditionActualValue(assessment, condition) {
  switch (condition.field) {
    case "AMOUNT": return `${assessment.amount} ${assessment.currency}`;
    case "COUNTRY_CODE": return assessment.countryCode;
    case "CATEGORY": return assessment.category;
    case "CURRENCY": return assessment.currency;
    case "MERCHANT_NAME": return assessment.merchantName;
    case "CUSTOMER_ID": return assessment.customerId;
    case "ATTRIBUTE": return assessment.attributes?.[condition.attributeKey];
    case "CUSTOMER_PREVIOUS_TRANSACTION_COUNT": {
      const historyAudit = assessment.auditTrail.find((audit) => audit.action === "HISTORY_CHECKED");
      return historyAudit?.details.match(/Prior customer transaction count=(\d+)/)?.[1];
    }
    default: return null;
  }
}

// Use the stored rule snapshot so later edits do not change the displayed explanation.
function matchedRuleDetails(assessment) {
  const matchedRules = assessment.ruleEvaluations.filter((rule) => rule.triggered);
  if (!matchedRules.length) return "<p>No fraud rules matched this transaction.</p>";

  return matchedRules.map((rule) => {
    let ruleDefinition;
    try {
      ruleDefinition = rule.ruleSnapshot ? JSON.parse(rule.ruleSnapshot) : null;
    } catch {
      ruleDefinition = null;
    }
    const conditionDetails = (Array.isArray(ruleDefinition?.conditions) ? ruleDefinition.conditions : [])
      .map((condition) => {
        const fieldName = condition.field === "ATTRIBUTE"
          ? `Attribute: ${condition.attributeKey}` : (conditionLabels[condition.field] || condition.field);
        const operator = operatorLabels[condition.operator] || condition.operator;
        const actual = conditionActualValue(assessment, condition);
        const actualText = actual == null ? "not available" : String(actual);
        return `<li>${escapeHtml(fieldName)}: ${escapeHtml(actualText)} <span class="condition-explanation">(rule ${escapeHtml(operator)} ${escapeHtml(condition.comparisonValue)})</span></li>`;
      }).join("");
    return `<article class="rule-item"><strong class="rule-code">${escapeHtml(ruleDefinition?.name || rule.ruleCode)}</strong>
      <p class="rule-reason">${escapeHtml(rule.reason || "A fraud rule matched this transaction.")}</p>
      ${conditionDetails ? `<ul class="risk-conditions">${conditionDetails}</ul>` : ""}
      <span class="risk-rule-code">Rule: ${escapeHtml(rule.ruleCode)}</span></article>`;
  }).join("");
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
      <div><strong>${flagged ? "Fraud review required" : "No fraud indicators"}</strong><small>${flagged ? "At least one rule was triggered. The payment system must enforce the review decision." : "No active rules were triggered."}</small></div>
      <span class="decision-tag">${escapeHtml(assessment.paymentDecision || "LEGACY")}</span>
    </div>
    <section class="response-section"><h3>Fraud risk details</h3><p class="risk-note">Matched rules indicate risk, not confirmed fraud.</p><div class="rule-list">${matchedRuleDetails(assessment)}</div></section>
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
          <option value="CUSTOMER_PREVIOUS_TRANSACTION_COUNT">Previous customer transactions</option>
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
  const administratorKey = ruleForm.elements.adminKey.value;
  ruleForm.reset();
  ruleForm.elements.adminKey.value = administratorKey;
  ruleForm.elements.code.disabled = false;
  ruleForm.elements.active.checked = true;
  conditions.replaceChildren();
  addCondition();
  ruleFormHeading.textContent = "New rule";
  saveRuleButton.textContent = "Create rule";
  cancelRuleEditButton.classList.add("hidden");
  setRuleMessage();
}

function loadRuleExample(exampleName) {
  const example = ruleExamples[exampleName];
  if (!example) return;

  resetRuleEditor();
  const uniqueSuffix = (globalThis.crypto?.randomUUID?.() || `${Date.now()}${Math.random().toString(36).slice(2)}`)
    .replaceAll("-", "").toUpperCase().slice(-12);
  ruleForm.elements.code.value = `${example.code}_${uniqueSuffix}`;
  ruleForm.elements.name.value = example.name;
  conditions.replaceChildren();
  example.conditions.forEach(addCondition);
  setRuleMessage("Example loaded. Review the active rule and create it when ready.");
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
  const transactionView = view === "transactions";
  transactionWorkspace.classList.toggle("hidden", !transactionView);
  transactionExamples.classList.toggle("hidden", !transactionView);
  rulesWorkspace.classList.toggle("hidden", !rulesView);
  document.querySelectorAll("[data-view]").forEach((button) => {
    button.classList.toggle("active", button.dataset.view === view);
  });
  if (rulesView) loadRules();
}

transactionForm.elements.occurredAt.value = localDateTimeNow();
addAttribute("deviceRiskScore", "82");
addAttributeButton.addEventListener("click", () => addAttribute());
document.querySelectorAll("[data-example]").forEach((button) => {
  button.addEventListener("click", () => loadExample(button.dataset.example));
});

transactionForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  if (!transactionForm.reportValidity()) return;

  const formData = new FormData(transactionForm);
  const occurredAt = new Date(formData.get("occurredAt"));
  const payload = {
    externalTransactionId: formData.get("externalTransactionId").trim(),
    customerId: formData.get("customerId").trim(),
    category: formData.get("category"),
    amount: Number(formData.get("amount")),
    currency: formData.get("currency").trim().toUpperCase(),
    merchantName: formData.get("merchantName").trim() || null,
    countryCode: formData.get("countryCode").trim().toUpperCase(),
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

document.querySelectorAll("[data-rule-example]").forEach((button) => {
  button.addEventListener("click", () => loadRuleExample(button.dataset.ruleExample));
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
    active: ruleForm.elements.active.checked,
    conditions: ruleConditions,
  };
  const editing = Boolean(editingRuleId);
  saveRuleButton.disabled = true;
  setRuleMessage(editing ? "Saving changes…" : "Creating rule…");
  try {
    const adminKey = ruleForm.elements.adminKey.value;
    const response = await fetch(editing ? `/api/v1/fraud-rules/${editingRuleId}` : "/api/v1/fraud-rules", {
      method: editing ? "PUT" : "POST",
      headers: { "Content-Type": "application/json", "Authorization": `Bearer ${adminKey}` },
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
