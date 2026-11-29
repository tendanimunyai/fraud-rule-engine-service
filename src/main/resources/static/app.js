const form = document.querySelector("#transaction-form");
const attributes = document.querySelector("#attributes");
const addAttributeButton = document.querySelector("#add-attribute");
const submitButton = document.querySelector("#submit-button");
const formMessage = document.querySelector("#form-message");
const emptyResult = document.querySelector("#empty-result");
const result = document.querySelector("#result");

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
