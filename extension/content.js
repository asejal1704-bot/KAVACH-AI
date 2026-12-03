
const KAVACH_KEYWORDS = [
  "internship",
  "intern",
  "job",
  "career",
  "recruitment",
  "recruiter",
  "placement",
  "hiring",
  "apply",
  "vacancy",
  "stipend"
];

let kavachScanning = false;
let kavachOverlayOpen = false;

document.addEventListener("click", function (event) {
  const link = event.target.closest("a[href]");

  if (!link || kavachScanning || kavachOverlayOpen) {
    return;
  }

  const url = link.href;
  const linkText = (link.innerText || link.textContent || "").trim();
  const searchText = (url + " " + linkText).toLowerCase();

  if (!url.startsWith("http://") && !url.startsWith("https://")) {
    return;
  }

  const isInternshipLink = KAVACH_KEYWORDS.some(keyword =>
    searchText.includes(keyword)
  );

  if (!isInternshipLink) {
    return;
  }

  event.preventDefault();
  event.stopPropagation();
  event.stopImmediatePropagation();

  kavachScanning = true;

  showKavachLoading();

  chrome.runtime.sendMessage(
    {
      type: "KAVACH_SCAN_LINK",
      url: url,
      linkText: linkText
    },
    function (response) {
      kavachScanning = false;

      if (chrome.runtime.lastError) {
        showKavachError(url, chrome.runtime.lastError.message);
        return;
      }

      if (!response || !response.success) {
        showKavachError(
          url,
          response?.error || "Unable to scan this link."
        );
        return;
      }

      showKavachResult(url, response.data);
    }
  );
}, true);


// ========================================
// KAVACH DESIGN SYSTEM
// ========================================

function getKavachStyles() {
  return `
    #kavach-overlay {
      --k-bg: #100812;
      --k-panel: #1b1020;
      --k-panel2: #241329;
      --k-border: rgba(220, 76, 220, 0.22);
      --k-magenta: #ed55e8;
      --k-pink: #ff8af4;
      --k-muted: #a994b0;
      --k-white: #fff7ff;
      --k-green: #52d6a0;
      --k-yellow: #ffbf69;
      --k-red: #ff647e;

      position: fixed;
      inset: 0;
      z-index: 2147483647;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 22px;
      box-sizing: border-box;
      overflow-y: auto;
      background:
        radial-gradient(ellipse at 15% 10%, rgba(183, 35, 174, .16), transparent 38%),
        radial-gradient(ellipse at 90% 90%, rgba(112, 34, 130, .18), transparent 38%),
        rgba(8, 4, 12, .97);
      color: var(--k-white);
      font-family: Arial, Helvetica, sans-serif;
      animation: kavachFadeIn .35s ease;
    }

    #kavach-overlay * {
      box-sizing: border-box;
    }

    #kavach-overlay .k-shell {
      width: 100%;
      max-width: 960px;
      max-height: 94vh;
      overflow-y: auto;
      padding: 27px;
      border: 1px solid var(--k-border);
      border-radius: 23px;
      background: linear-gradient(145deg, #1b1021, #120b17 75%);
      box-shadow: 0 25px 90px rgba(0,0,0,.55), 0 0 45px rgba(210,45,205,.10);
      scrollbar-width: thin;
      scrollbar-color: #783078 transparent;
    }

    #kavach-overlay .k-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 15px;
      padding-bottom: 21px;
      border-bottom: 1px solid rgba(255,255,255,.08);
    }

    #kavach-overlay .k-brand {
      display: flex;
      align-items: center;
      gap: 13px;
    }

    #kavach-overlay .k-logo {
      width: 46px;
      height: 46px;
      display: grid;
      place-items: center;
      border-radius: 14px;
      font-size: 23px;
      background: linear-gradient(135deg, #a928a9, #541b68);
      box-shadow: 0 0 24px rgba(220,65,215,.25);
    }

    #kavach-overlay .k-brand-name {
      color: var(--k-white);
      font-size: 22px;
      font-weight: 800;
      letter-spacing: 2px;
      margin: 0;
    }

    #kavach-overlay .k-brand-sub {
      color: var(--k-muted);
      font-size: 10px;
      letter-spacing: 2px;
      margin-top: 5px;
    }

    #kavach-overlay .k-live {
      color: var(--k-green);
      font-size: 11px;
      letter-spacing: 1.3px;
      border: 1px solid rgba(82,214,160,.25);
      background: rgba(82,214,160,.07);
      padding: 9px 12px;
      border-radius: 30px;
      white-space: nowrap;
    }

    #kavach-overlay .k-live-dot {
      display: inline-block;
      height: 7px;
      width: 7px;
      border-radius: 50%;
      background: var(--k-green);
      margin-right: 7px;
      box-shadow: 0 0 10px var(--k-green);
    }

    #kavach-overlay .k-title {
      margin: 25px 0 7px;
      font-size: 23px;
      font-weight: 700;
    }

    #kavach-overlay .k-subtitle {
      color: var(--k-muted);
      font-size: 13px;
      line-height: 1.6;
      margin: 0 0 21px;
    }

    #kavach-overlay .k-main-grid {
      display: grid;
      grid-template-columns: minmax(220px, .85fr) minmax(0, 1.5fr);
      gap: 17px;
    }

    #kavach-overlay .k-card {
      background: linear-gradient(145deg, rgba(42,23,49,.9), rgba(27,15,34,.95));
      border: 1px solid var(--k-border);
      border-radius: 17px;
      padding: 20px;
      min-width: 0;
    }

    #kavach-overlay .k-card-label {
      color: var(--k-muted);
      font-size: 10px;
      letter-spacing: 1.7px;
      font-weight: 700;
      margin-bottom: 18px;
    }

    #kavach-overlay .k-score-area {
      display: flex;
      justify-content: center;
      align-items: center;
      padding: 8px 0 13px;
    }

    #kavach-overlay .k-score-ring {
      width: 178px;
      height: 178px;
      border-radius: 50%;
      display: grid;
      place-items: center;
      background: conic-gradient(
        var(--k-score-color) var(--k-score-angle),
        rgba(255,255,255,.07) var(--k-score-angle)
      );
      position: relative;
      box-shadow: 0 0 30px rgba(221,63,215,.10);
      animation: kavachRingIn 1s ease;
    }

    #kavach-overlay .k-score-ring::before {
      content: "";
      position: absolute;
      inset: 10px;
      border-radius: 50%;
      background: #1a1021;
      border: 1px solid rgba(255,255,255,.06);
    }

    #kavach-overlay .k-score-inner {
      position: relative;
      text-align: center;
    }

    #kavach-overlay .k-score-number {
      font-size: 43px;
      font-weight: 800;
      line-height: 1;
      color: var(--k-score-color);
    }

    #kavach-overlay .k-score-total {
      color: var(--k-muted);
      font-size: 12px;
      margin-top: 6px;
    }

    #kavach-overlay .k-risk-status {
      text-align: center;
      color: var(--k-score-color);
      font-size: 13px;
      font-weight: 800;
      letter-spacing: 2px;
      margin-top: 5px;
    }

    #kavach-overlay .k-risk-note {
      color: var(--k-muted);
      text-align: center;
      font-size: 11px;
      line-height: 1.5;
      margin-top: 12px;
    }

    #kavach-overlay .k-section-title {
      font-size: 13px;
      font-weight: 700;
      color: var(--k-pink);
      margin: 0 0 14px;
      letter-spacing: .5px;
    }

    #kavach-overlay .k-info-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 13px;
    }

    #kavach-overlay .k-info-card {
      background: rgba(15,8,20,.48);
      border: 1px solid rgba(255,255,255,.07);
      border-radius: 13px;
      padding: 16px;
      min-width: 0;
    }

    #kavach-overlay .k-info-icon {
      font-size: 19px;
      margin-bottom: 10px;
    }

    #kavach-overlay .k-info-heading {
      color: var(--k-white);
      font-size: 12px;
      font-weight: 700;
      margin-bottom: 9px;
    }

    #kavach-overlay .k-info-content {
      color: #cbbbd0;
      font-size: 12px;
      line-height: 1.65;
      overflow-wrap: anywhere;
    }

    #kavach-overlay .k-status {
      display: inline-block;
      padding: 6px 9px;
      border-radius: 7px;
      background: rgba(237,85,232,.10);
      color: var(--k-pink);
      font-size: 10px;
      font-weight: 800;
      letter-spacing: .8px;
      overflow-wrap: anywhere;
    }

    #kavach-overlay .k-summary {
      margin-top: 16px;
    }

    #kavach-overlay .k-summary-text {
      color: #d9cbdc;
      font-size: 13px;
      line-height: 1.75;
      margin: 0;
      overflow-wrap: anywhere;
    }

    #kavach-overlay .k-warning-list {
      padding-left: 18px;
      margin: 0;
    }

    #kavach-overlay .k-warning-list li {
      color: #e7dce9;
      font-size: 12px;
      line-height: 1.6;
      margin-bottom: 8px;
    }

    #kavach-overlay .k-warning-list li::marker {
      color: var(--k-pink);
    }

    #kavach-overlay .k-url {
      margin-top: 17px;
      padding: 13px 15px;
      border-radius: 11px;
      border: 1px solid rgba(255,255,255,.07);
      background: rgba(8,4,12,.42);
      color: var(--k-muted);
      font-size: 11px;
      line-height: 1.6;
      overflow-wrap: anywhere;
    }

    #kavach-overlay .k-url strong {
      display: block;
      color: var(--k-pink);
      font-size: 10px;
      letter-spacing: 1px;
      margin-bottom: 5px;
    }

    #kavach-overlay .k-disclaimer {
      margin: 15px 0 0;
      color: #907e97;
      font-size: 10px;
      line-height: 1.6;
      text-align: center;
    }

    #kavach-overlay .k-actions {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 12px;
      margin-top: 21px;
    }

    #kavach-overlay .k-button {
      min-height: 49px;
      border-radius: 11px;
      padding: 13px 16px;
      font-size: 11px;
      font-weight: 800;
      letter-spacing: 1px;
      cursor: pointer;
      transition: transform .2s ease, box-shadow .2s ease, background .2s ease;
    }

    #kavach-overlay .k-button:hover {
      transform: translateY(-2px);
    }

    #kavach-overlay .k-primary {
      border: 1px solid #ed55e8;
      color: white;
      background: linear-gradient(100deg, #a926a9, #d33acb);
      box-shadow: 0 7px 22px rgba(211,58,203,.20);
    }

    #kavach-overlay .k-primary:hover {
      box-shadow: 0 9px 28px rgba(211,58,203,.35);
    }

    #kavach-overlay .k-secondary {
      border: 1px solid rgba(237,85,232,.42);
      color: #f3b5ef;
      background: rgba(237,85,232,.05);
    }

    #kavach-overlay .k-secondary:hover {
      background: rgba(237,85,232,.12);
    }

    #kavach-overlay .k-loading-card {
      max-width: 440px;
      width: 100%;
      text-align: center;
      padding: 42px 30px;
      background: #1b1020;
      border: 1px solid var(--k-border);
      border-radius: 22px;
      box-shadow: 0 0 55px rgba(220,50,210,.12);
    }

    #kavach-overlay .k-loader {
      width: 65px;
      height: 65px;
      margin: 0 auto 22px;
      border-radius: 50%;
      border: 3px solid rgba(237,85,232,.15);
      border-top-color: var(--k-magenta);
      border-right-color: var(--k-pink);
      animation: kavachSpin .9s linear infinite;
    }

    #kavach-overlay .k-loading-text {
      color: var(--k-muted);
      font-size: 13px;
      line-height: 1.7;
    }

    #kavach-overlay .k-error-icon {
      font-size: 43px;
      margin-bottom: 12px;
    }

    #kavach-overlay .k-error-message {
      color: var(--k-muted);
      font-size: 12px;
      line-height: 1.6;
      overflow-wrap: anywhere;
    }

    @keyframes kavachSpin {
      to { transform: rotate(360deg); }
    }

    @keyframes kavachFadeIn {
      from { opacity: 0; }
      to { opacity: 1; }
    }

    @keyframes kavachRingIn {
      from { transform: rotate(-90deg) scale(.88); opacity: .3; }
      to { transform: rotate(0) scale(1); opacity: 1; }
    }

    @media (max-width: 650px) {
      #kavach-overlay {
        padding: 10px;
        align-items: flex-start;
      }

      #kavach-overlay .k-shell {
        padding: 17px;
        max-height: 97vh;
      }

      #kavach-overlay .k-main-grid {
        grid-template-columns: 1fr;
      }

      #kavach-overlay .k-info-grid {
        grid-template-columns: 1fr;
      }

      #kavach-overlay .k-score-ring {
        width: 155px;
        height: 155px;
      }

      #kavach-overlay .k-actions {
        grid-template-columns: 1fr;
      }

      #kavach-overlay .k-brand-name {
        font-size: 19px;
      }
    }
  `;
}


// ========================================
// OVERLAY
// ========================================

function createOverlay() {
  const existing = document.getElementById("kavach-overlay");

  if (existing) {
    existing.remove();
  }

  const overlay = document.createElement("div");
  overlay.id = "kavach-overlay";
  overlay.innerHTML = `<style>${getKavachStyles()}</style>`;

  document.documentElement.appendChild(overlay);
  kavachOverlayOpen = true;

  return overlay;
}


// ========================================
// LOADING SCREEN
// ========================================

function showKavachLoading() {
  const overlay = createOverlay();

  overlay.insertAdjacentHTML("beforeend", `
    <div class="k-loading-card">
      <div class="k-loader"></div>

      <div class="k-brand-name" style="color:#ed55e8;">
        KAVACH
      </div>

      <h2 style="font-size:20px;margin:12px 0;">
        Security Scan in Progress
      </h2>

      <p class="k-loading-text">
        Analysing internship link, checking suspicious indicators
        and preparing your safety report.
      </p>

      <div style="
        color:#ed55e8;
        font-size:10px;
        letter-spacing:2px;
        margin-top:22px;
      ">
        KAVACH SECURITY INTELLIGENCE
      </div>
    </div>
  `);
}


// ========================================
// RESULT SCREEN
// ========================================

function showKavachResult(url, data) {
  const overlay = createOverlay();

  const risk = data.risk_analysis || {};
  const verification = data.company_verification || {};

  const rawScore = Number(risk.risk_score);
  const validScore = Number.isFinite(rawScore);
  const score = validScore
    ? Math.max(0, Math.min(100, rawScore))
    : null;

  const level = String(risk.risk_level || "UNKNOWN").toUpperCase();

  const riskColor =
    level === "HIGH" ? "#ff647e" :
    level === "MEDIUM" ? "#ffbf69" :
    level === "LOW" ? "#52d6a0" : "#ed55e8";

  const warnings = Array.isArray(risk.warnings)
    ? risk.warnings
    : [];

  const recommendation = risk.recommendation ||
    "Review the available information before proceeding.";

  const verificationStatus =
    verification.verification_status ||
    verification.status ||
    "UNVERIFIED / NOT CONFIRMED";

  const warningHTML = warnings.length
    ? warnings.map(item => {
        const message = typeof item === "string"
          ? item
          : item.message || item.description || JSON.stringify(item);

        return `<li>${escapeHTML(message)}</li>`;
      }).join("")
    : "<li>No configured warning indicators were detected in this scan.</li>";

  const scoreAngle = score === null ? 0 : score * 3.6;

  overlay.insertAdjacentHTML("beforeend", `
    <div class="k-shell">

      <div class="k-header">
        <div class="k-brand">
          <div class="k-logo">🛡️</div>
          <div>
            <h1 class="k-brand-name">KAVACH</h1>
            <div class="k-brand-sub">SECURITY INTELLIGENCE</div>
          </div>
        </div>

        <div class="k-live">
          <span class="k-live-dot"></span>
          SCAN COMPLETE
        </div>
      </div>

      <h2 class="k-title">Internship Link Analysis</h2>

      <p class="k-subtitle">
        Your link has been analysed. Review the security findings
        before deciding whether to continue.
      </p>

      <div class="k-main-grid">

        <!-- RISK SCORE -->
        <div class="k-card">
          <div class="k-card-label">01 / RISK ASSESSMENT</div>

          <div class="k-score-area">
            <div
              class="k-score-ring"
              style="
                --k-score-color:${riskColor};
                --k-score-angle:${scoreAngle}deg;
              "
            >
              <div class="k-score-inner">
                <div class="k-score-number">
                  ${score === null ? "N/A" : score}
                </div>
                <div class="k-score-total">OUT OF 100</div>
              </div>
            </div>
          </div>

          <div
            class="k-risk-status"
            style="--k-score-color:${riskColor};"
          >
            ${escapeHTML(level)} RISK
          </div>

          <p class="k-risk-note">
            Risk score based on the configured detection indicators.
          </p>
        </div>


        <!-- THREAT AND VERIFICATION -->
        <div class="k-card">
          <div class="k-card-label">02 / SECURITY INTELLIGENCE</div>

          <div class="k-info-grid">

            <div class="k-info-card">
              <div class="k-info-icon">⚠️</div>
              <div class="k-info-heading">Threat Signals</div>

              <div class="k-info-content">
                <ul class="k-warning-list">
                  ${warningHTML}
                </ul>
              </div>
            </div>

            <div class="k-info-card">
              <div class="k-info-icon">🔎</div>
              <div class="k-info-heading">Company Verification</div>

              <div class="k-info-content">
                <span class="k-status">
                  ${escapeHTML(verificationStatus)}
                </span>
                <p style="margin:12px 0 0;">
                  Verification status is based on the information
                  available to this scan.
                </p>
              </div>
            </div>

          </div>
        </div>

      </div>


      <!-- INTELLIGENCE SUMMARY -->
      <div class="k-card k-summary">
        <div class="k-card-label">03 / INTELLIGENCE SUMMARY</div>

        <h3 class="k-section-title">
          KAVACH Recommendation
        </h3>

        <p class="k-summary-text">
          ${escapeHTML(String(recommendation))}
        </p>

        <div class="k-url">
          <strong>ANALYSED DESTINATION</strong>
          ${escapeHTML(url)}
        </div>
      </div>


      <p class="k-disclaimer">
        A LOW risk score does not guarantee that a link or internship
        offer is safe. Always verify independently before sharing
        personal information or making payments.
      </p>


      <!-- ACTION BUTTONS -->
      <div class="k-actions">

        <button id="kavach-back" class="k-button k-primary">
          ← &nbsp; RETURN TO SAFETY
        </button>

        <button id="kavach-continue" class="k-button k-secondary">
          PROCEED AT OWN RISK &nbsp; →
        </button>

      </div>

    </div>
  `);

  document.getElementById("kavach-back").onclick = () => {
    closeKavachOverlay();
  };

  document.getElementById("kavach-continue").onclick = () => {
    window.location.assign(url);
  };
}


// ========================================
// ERROR SCREEN
// ========================================

function showKavachError(url, error) {
  const overlay = createOverlay();

  overlay.insertAdjacentHTML("beforeend", `
    <div class="k-loading-card">

      <div class="k-error-icon">⚠️</div>

      <div class="k-brand-name" style="color:#ed55e8;">
        KAVACH
      </div>

      <h2 style="font-size:21px;margin:13px 0;">
        Scan Unavailable
      </h2>

      <p class="k-error-message">
        KAVACH could not connect to its analysis service.
        This link has not been verified.
      </p>

      <div class="k-url" style="text-align:left;">
        <strong>ERROR DETAILS</strong>
        ${escapeHTML(error)}
      </div>

      <p style="
        color:#ffbf69;
        font-size:12px;
        line-height:1.6;
        margin-top:18px;
      ">
        Continuing without a successful scan is at your own risk.
      </p>

      <div class="k-actions">
        <button id="kavach-error-back" class="k-button k-primary">
          RETURN TO SAFETY
        </button>

        <button id="kavach-error-continue" class="k-button k-secondary">
          CONTINUE ANYWAY
        </button>
      </div>

    </div>
  `);

  document.getElementById("kavach-error-back").onclick = () => {
    closeKavachOverlay();
  };

  document.getElementById("kavach-error-continue").onclick = () => {
    window.location.assign(url);
  };
}


// ========================================
// CLOSE OVERLAY
// ========================================

function closeKavachOverlay() {
  const overlay = document.getElementById("kavach-overlay");

  if (overlay) {
    overlay.remove();
  }

  kavachOverlayOpen = false;
}


// ========================================
// HTML SAFETY
// ========================================

function escapeHTML(value) {
  return String(value).replace(/[&<>"']/g, character => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#039;"
  })[character]);
}
