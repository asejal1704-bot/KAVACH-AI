import jsPDF from 'jspdf'
import { useEffect, useState } from 'react'
import './App.css'
import {
  analyzeInternship,
  getScanHistory,
  getScanReport
} from './services/api'

function App() {
  const [form, setForm] = useState({
    url: '',
    company_name: '',
    internship_role: '',
    offer_text: '',
    recruiter_details: '',
    recruiter_name: '',
    recruiter_email: '',
    contact_info: ''
  })

  const [result, setResult] = useState(null)
  const [history, setHistory] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [selectedReport, setSelectedReport] = useState(null)
  const [reportLoading, setReportLoading] = useState(false)

  async function loadHistory() {
    try {
      const data = await getScanHistory()
      setHistory(data.history || [])
    } catch (err) {
      console.error('History error:', err)
    }
  }

  useEffect(() => {
    loadHistory()
  }, [])

  async function openReport(scanId) {
    setReportLoading(true)
    setError('')
    setSelectedReport(null)

    try {
      const report = await getScanReport(scanId)
      setSelectedReport(report)
      setTimeout(() => {
        document.getElementById('full-report')?.scrollIntoView({
          behavior: 'smooth',
          block: 'start'
        })
      }, 100)
    } catch (err) {
      setError(err.message || 'Unable to open report.')
    } finally {
      setReportLoading(false)
    }
  }
  function downloadReportPDF() {
  if (!selectedReport) return

  const doc = new jsPDF()
  const report = selectedReport
  const risk = report.risk_analysis
  const internship = report.internship_details
  const verification = report.company_verification
  const nextSteps = report.actionable_next_steps
  const requirements = report.information_requirements

  let y = 20

  function addText(label, value) {
    const content = `${label}: ${value || 'Not available'}`
    const lines = doc.splitTextToSize(content, 170)

    if (y + lines.length * 7 > 275) {
      doc.addPage()
      y = 20
    }

    doc.text(lines, 20, y)
    y += lines.length * 7 + 4
  }

  doc.setFontSize(22)
  doc.setTextColor(190, 30, 120)
  doc.text('KAVACH', 20, y)
  y += 10

  doc.setFontSize(11)
  doc.setTextColor(70, 50, 70)
  doc.text('INTERNSHIP SAFETY ASSESSMENT REPORT', 20, y)
  y += 12

  doc.setDrawColor(210, 50, 140)
  doc.line(20, y, 190, y)
  y += 12

  doc.setFontSize(14)
  doc.setTextColor(30, 20, 35)
  doc.text('Risk Assessment', 20, y)
  y += 9

  doc.setFontSize(10)
  addText('Scan ID', report.scan_details?.scan_id)
  addText('Risk Level', risk?.risk_level)
  addText('Risk Score', `${risk?.risk_score ?? 'N/A'} / 100`)
  addText('Recommendation', risk?.recommendation)

  y += 5
  doc.setFontSize(14)
  doc.text('Internship Details', 20, y)
  y += 9
  doc.setFontSize(10)

  addText('Company', internship?.company_name)
  addText('Role', internship?.internship_role)
  addText('Website', internship?.url)
  addText('Recruiter', internship?.recruiter_name)
  addText('Recruiter Email', internship?.recruiter_email)
  addText('Contact', internship?.contact_info)
  addText('Offer Description', internship?.offer_text)

  y += 5
  doc.setFontSize(14)
  doc.text('Detected Warnings', 20, y)
  y += 9
  doc.setFontSize(10)

  if (risk?.warnings?.length) {
    risk.warnings.forEach((warning, index) => {
      addText(`Warning ${index + 1}`, warning)
    })
  } else {
    addText('Warnings', 'No configured warning indicators detected.')
  }

  y += 5
  doc.setFontSize(14)
  doc.text('Company Verification', 20, y)
  y += 9
  doc.setFontSize(10)

  addText('Status', verification?.verification_status)
  addText('Message', verification?.message)

  y += 5
  doc.setFontSize(14)
  doc.text('Recommended Actions', 20, y)
  y += 9
  doc.setFontSize(10)

  nextSteps?.actions?.forEach((action, index) => {
    addText(`Action ${index + 1}`, action)
  })

  y += 5
  doc.setFontSize(14)
  doc.text('Things to Avoid', 20, y)
  y += 9
  doc.setFontSize(10)

  nextSteps?.avoid?.forEach((item, index) => {
    addText(`Avoid ${index + 1}`, item)
  })

  y += 5
  doc.setFontSize(14)
  doc.text('Additional Information', 20, y)
  y += 9
  doc.setFontSize(10)

  addText('Message', requirements?.message)

  requirements?.additional_questions?.forEach((question, index) => {
    addText(`Question ${index + 1}`, question)
  })

  y += 8
  doc.setFontSize(9)
  addText(
    'Important Disclaimer',
    report.important_disclaimer ||
    'This is a preliminary assessment, not proof that an internship is genuine or fraudulent. Independently verify the company and recruiter.'
  )

  const scanId = report.scan_details?.scan_id || 'report'
  doc.save(`KAVACH_Scan_Report_${scanId}.pdf`)
}

  function handleChange(event) {
    const { name, value } = event.target
    setForm(previous => ({
      ...previous,
      [name]: value
    }))
  }

  async function handleScan(event) {
    event.preventDefault()
    setLoading(true)
    setError('')
    setResult(null)
    setSelectedReport(null)

    try {
      const data = await analyzeInternship(form)
      setResult(data)
      await loadHistory()
    } catch (err) {
      setError(err.message || 'Something went wrong. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  const risk = result?.risk_analysis
  const report = selectedReport
  const reportRisk = report?.risk_analysis
  const verification = report?.company_verification
  const requirements = report?.information_requirements
  const nextSteps = report?.actionable_next_steps
  const internship = report?.internship_details

  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-icon">K</div>
          <div>
            <h2>KAVACH</h2>
            <span>INTERNSHIP SECURITY</span>
          </div>
        </div>

        <div className="menu-label">WORKSPACE</div>

        <nav className="navigation">
          <a className="nav-item active" href="#dashboard">◈ Dashboard</a>
          <a className="nav-item" href="#scan">⌕ Scan Internship</a>
          <a className="nav-item" href="#history">◷ Scan History</a>
          <a className="nav-item" href="#verification">⬡ Company Verification</a>
        </nav>

        <div className="menu-label">RESOURCES</div>

        <nav className="navigation">
          <a className="nav-item" href="#safety">♡ Safety Guide</a>
        </nav>

        <div className="sidebar-bottom">
          <div className="shield-symbol">✦</div>
          <p>Your safety matters.</p>
          <span>Think safe. Apply smart.</span>
        </div>
      </aside>

      <main className="main-content" id="dashboard">
        <header className="topbar">
          <div>
            <span className="breadcrumb">WORKSPACE / DASHBOARD</span>
            <h3>Student Dashboard</h3>
          </div>

          <div className="profile">
            <div className="online-dot"></div>
            <span>Student Space</span>
            <div className="profile-avatar">S</div>
          </div>
        </header>

        <section className="welcome-section">
          <div>
            <span className="eyebrow">✦ YOUR DIGITAL SAFETY COMPANION</span>
            <h1>
              Opportunities are exciting.<br />
              <span>Stay protected.</span>
            </h1>
            <p>
              Check internship offers, identify suspicious signals
              and make informed decisions before you apply.
            </p>
          </div>

          <div className="welcome-art">
            <div className="orbit orbit-one"></div>
            <div className="orbit orbit-two"></div>
            <div className="big-shield">⬡</div>
            <div className="art-glow"></div>
          </div>
        </section>

        <section className="stats-grid">
          <div className="stat-card">
            <span className="stat-icon">⌕</span>
            <p>TOTAL SCANS</p>
            <h2>{history.length}</h2>
            <span className="stat-note">Saved internship checks</span>
          </div>

          <div className="stat-card">
            <span className="stat-icon pink">◈</span>
            <p>HIGH RISK OFFERS</p>
            <h2>
              {history.filter(item => item.risk_level === 'HIGH').length}
            </h2>
            <span className="stat-note">Offers needing attention</span>
          </div>

          <div className="stat-card">
            <span className="stat-icon purple">⬡</span>
            <p>COMPANIES REVIEWED</p>
            <h2>
              {new Set(
                history
                  .map(item => item.company_name?.trim().toLowerCase())
                  .filter(Boolean)
              ).size}
            </h2>
            <span className="stat-note">Unique company names scanned</span>
          </div>
        </section>

        <section className="scan-section" id="scan">
          <div className="section-heading">
            <div>
              <span className="eyebrow">START HERE</span>
              <h2>Scan an Internship</h2>
              <p>Let's check whether an opportunity deserves your trust.</p>
            </div>
            <span className="scan-tag">✦ SMART SAFETY CHECK</span>
          </div>

          <form className="scan-card" onSubmit={handleScan}>
            <label>INTERNSHIP WEBSITE URL</label>

            <div className="url-input">
              <span>↗</span>
              <input
                type="text"
                name="url"
                value={form.url}
                onChange={handleChange}
                placeholder="https://example.com/internship"
              />
            </div>

            <div className="or-divider">
              <span>ENTER INTERNSHIP DETAILS</span>
            </div>

            <div className="form-grid">
              <div className="form-field">
                <label>COMPANY NAME</label>
                <input
                  name="company_name"
                  value={form.company_name}
                  onChange={handleChange}
                  placeholder="Enter company name"
                />
              </div>

              <div className="form-field">
                <label>INTERNSHIP ROLE</label>
                <input
                  name="internship_role"
                  value={form.internship_role}
                  onChange={handleChange}
                  placeholder="e.g. Data Analyst Intern"
                />
              </div>

              <div className="form-field">
                <label>RECRUITER NAME</label>
                <input
                  name="recruiter_name"
                  value={form.recruiter_name}
                  onChange={handleChange}
                  placeholder="Recruiter name (optional)"
                />
              </div>

              <div className="form-field">
                <label>RECRUITER EMAIL</label>
                <input
                  type="email"
                  name="recruiter_email"
                  value={form.recruiter_email}
                  onChange={handleChange}
                  placeholder="Recruiter email (optional)"
                />
              </div>

              <div className="form-field">
                <label>RECRUITER CONTACT DETAILS</label>
                <input
                  name="recruiter_details"
                  value={form.recruiter_details}
                  onChange={handleChange}
                  placeholder="Recruiter information"
                />
              </div>

              <div className="form-field">
                <label>OTHER CONTACT INFORMATION</label>
                <input
                  name="contact_info"
                  value={form.contact_info}
                  onChange={handleChange}
                  placeholder="Phone or other contact (optional)"
                />
              </div>
            </div>

            <div className="form-field full-field">
              <label>INTERNSHIP / OFFER DESCRIPTION</label>
              <textarea
                name="offer_text"
                value={form.offer_text}
                onChange={handleChange}
                placeholder="Paste the internship description or offer message here..."
                rows="5"
              />
            </div>

            <div className="scan-footer">
              <span>
                ✧ Preliminary safety analysis. Never enter passwords, OTPs
                or banking details.
              </span>

              <button
                className="scan-button"
                type="submit"
                disabled={loading}
              >
                {loading ? 'Analysing...' : '⌕ Analyse Internship'}
              </button>
            </div>
          </form>

          {error && (
            <div className="error-message">
              <strong>Something went wrong</strong>
              <p>{error}</p>
            </div>
          )}
        </section>

        {result && (
          <section className="result-section">
            <div className="section-heading">
              <div>
                <span className="eyebrow">SCAN COMPLETE</span>
                <h2>Safety Assessment</h2>
                <p>Review the findings before making a decision.</p>
              </div>
              <span className="scan-tag">SCAN #{result.scan_id}</span>
            </div>

            <div className="result-card">
              <div className="risk-summary">
                <div>
                  <span className="result-label">RISK LEVEL</span>
                  <h2 className={`risk-${risk?.risk_level?.toLowerCase()}`}>
                    {risk?.risk_level}
                  </h2>
                  <p>{risk?.recommendation}</p>
                </div>

                <div className="risk-score">
                  <strong>{risk?.risk_score}</strong>
                  <span> / 100</span>
                  <small>RISK SCORE</small>
                </div>
              </div>

              <div className="result-divider"></div>

              <h3>Detected Warnings</h3>

              {risk?.warnings?.length > 0 ? (
                <ul className="result-list warning-list">
                  {risk.warnings.map((warning, index) => (
                    <li key={index}>{warning}</li>
                  ))}
                </ul>
              ) : (
                <p className="empty-result">
                  No configured warning indicators were found in the
                  supplied details.
                </p>
              )}

              {risk?.positive_signals?.length > 0 && (
                <>
                  <h3>Positive Signals</h3>
                  <ul className="result-list">
                    {risk.positive_signals.map((signal, index) => (
                      <li key={index}>{signal}</li>
                    ))}
                  </ul>
                </>
              )}

              <h3>Company Verification</h3>
              <p className="verification-status">
                Status: {result.company_verification?.verification_status || 'UNVERIFIED'}
              </p>
              <p className="empty-result">
                {result.company_verification?.message ||
                  'Company information requires independent review.'}
              </p>

              <h3>What should you do next?</h3>
              <div className="action-group">
                {result.actionable_next_steps?.actions?.map((action, index) => (
                  <p key={index}>✦ {action}</p>
                ))}
              </div>

              <h3>What should you avoid?</h3>
              <div className="action-group">
                {result.actionable_next_steps?.avoid?.map((item, index) => (
                  <p key={index}>! {item}</p>
                ))}
              </div>

              <p className="disclaimer">{risk?.important_note}</p>

              <button
                className="report-button"
                onClick={() => openReport(result.scan_id)}
                disabled={reportLoading}
              >
                {reportLoading ? 'Opening report...' : 'View Complete Scan Report ↗'}
              </button>
            </div>
          </section>
        )}

        <section className="bottom-grid">
          <div className="small-card" id="history">
            <div className="small-card-icon">◷</div>
            <h3>Recent Scan Activity</h3>

            {history.length === 0 ? (
              <p>Your previous internship checks will appear here.</p>
            ) : (
              history.slice(0, 5).map(item => (
                <div className="history-item" key={item.id}>
                  <div>
                    <strong>{item.company_name || 'Unnamed company'}</strong>
                    <span>Scan #{item.id}</span>
                  </div>

                  <span className={`history-risk risk-${item.risk_level.toLowerCase()}`}>
                    {item.risk_level}
                  </span>

                  <button
                    className="history-view-button"
                    onClick={() => openReport(item.id)}
                    disabled={reportLoading}
                  >
                    View Report
                  </button>
                </div>
              ))
            )}
          </div>

          <div className="small-card" id="verification">
            <div className="small-card-icon">⬡</div>
            <h3>Company Verification</h3>
            <p>
              Review available company and recruiter information
              in each scan report.
            </p>
          </div>
        </section>

        {report && (
          <section className="full-report-section" id="full-report">
            <div className="section-heading">
              <div>
                <span className="eyebrow">KAVACH / DETAILED RECORD</span>
                <h2>Complete Scan Report</h2>
                <p>Detailed information from your saved internship assessment.</p>
              </div>

              <span className="scan-tag">
                SCAN #{report.scan_details?.scan_id}
              </span>
            </div>

            <div className="report-card">
              <div className="report-top">
                <div>
                  <span className="result-label">ASSESSMENT RESULT</span>
                  <h2 className={`risk-${reportRisk?.risk_level?.toLowerCase()}`}>
                    {reportRisk?.risk_level || 'UNKNOWN'}
                  </h2>
                  <p>{reportRisk?.recommendation || 'No recommendation available.'}</p>
                </div>

                <div className="risk-score">
                  <strong>{reportRisk?.risk_score ?? '—'}</strong>
                  <span> / 100</span>
                  <small>RISK SCORE</small>
                </div>
              </div>

              <div className="result-divider"></div>

              <h3>01. Internship Information</h3>
              <div className="report-details-grid">
                <div>
                  <span>COMPANY</span>
                  <strong>{internship?.company_name || 'Not provided'}</strong>
                </div>
                <div>
                  <span>INTERNSHIP ROLE</span>
                  <strong>{internship?.internship_role || 'Not provided'}</strong>
                </div>
                <div>
                  <span>WEBSITE URL</span>
                  <strong>{internship?.url || 'Not provided'}</strong>
                </div>
                <div>
                  <span>RECRUITER NAME</span>
                  <strong>{internship?.recruiter_name || 'Not provided'}</strong>
                </div>
                <div>
                  <span>RECRUITER EMAIL</span>
                  <strong>{internship?.recruiter_email || 'Not provided'}</strong>
                </div>
                <div>
                  <span>CONTACT INFORMATION</span>
                  <strong>{internship?.contact_info || 'Not provided'}</strong>
                </div>
              </div>

              {internship?.offer_text && (
                <>
                  <h3>Offer Description</h3>
                  <p className="report-text">{internship.offer_text}</p>
                </>
              )}

              <div className="result-divider"></div>

              <h3>02. Risk Analysis</h3>
              <h4>Detected Warnings</h4>
              {reportRisk?.warnings?.length ? (
                <ul className="result-list warning-list">
                  {reportRisk.warnings.map((warning, index) => (
                    <li key={index}>{warning}</li>
                  ))}
                </ul>
              ) : (
                <p className="empty-result">No configured warning indicators were detected.</p>
              )}

              {reportRisk?.positive_signals?.length > 0 && (
                <>
                  <h4>Positive Signals</h4>
                  <ul className="result-list">
                    {reportRisk.positive_signals.map((signal, index) => (
                      <li key={index}>{signal}</li>
                    ))}
                  </ul>
                </>
              )}

              <div className="result-divider"></div>

              <h3>03. Company Verification</h3>
              <p className="verification-status">
                Status: {verification?.verification_status || 'UNVERIFIED'}
              </p>
              <p className="report-text">
                {verification?.message || 'Company information requires independent review.'}
              </p>

              {verification?.evidence?.length > 0 && (
                <>
                  <h4>Available Evidence</h4>
                  <ul className="result-list">
                    {verification.evidence.map((item, index) => (
                      <li key={index}>
                        {typeof item === 'string' ? item : JSON.stringify(item)}
                      </li>
                    ))}
                  </ul>
                </>
              )}

              {verification?.missing_information?.length > 0 && (
                <>
                  <h4>Information Still Needed</h4>
                  <ul className="result-list">
                    {verification.missing_information.map((item, index) => (
                      <li key={index}>{item}</li>
                    ))}
                  </ul>
                </>
              )}

              <div className="result-divider"></div>

              <h3>04. Additional Information Requirements</h3>
              <p className="report-text">
                {requirements?.message || 'No additional information requirements available.'}
              </p>

              {requirements?.required_fields?.length > 0 && (
                <>
                  <h4>Information Fields</h4>
                  <ul className="result-list">
                    {requirements.required_fields.map((field, index) => (
                      <li key={index}>{field.replaceAll('_', ' ')}</li>
                    ))}
                  </ul>
                </>
              )}

              {requirements?.additional_questions?.length > 0 && (
                <>
                  <h4>Questions to Consider</h4>
                  <ul className="result-list">
                    {requirements.additional_questions.map((question, index) => (
                      <li key={index}>{question}</li>
                    ))}
                  </ul>
                </>
              )}

              <div className="result-divider"></div>

              <h3>05. Recommended Next Steps</h3>
              {nextSteps?.actions?.length > 0 ? (
                <div className="action-group">
                  {nextSteps.actions.map((action, index) => (
                    <p key={index}>✦ {action}</p>
                  ))}
                </div>
              ) : (
                <p className="empty-result">No additional actions available.</p>
              )}

              <h4>Things to Avoid</h4>
              {nextSteps?.avoid?.length > 0 ? (
                <div className="action-group">
                  {nextSteps.avoid.map((item, index) => (
                    <p key={index}>! {item}</p>
                  ))}
                </div>
              ) : (
                <p className="empty-result">No additional avoid-list available.</p>
              )}

              {report.student_safety_guidance && (
                <>
                  <div className="result-divider"></div>
                  <h3>06. Student Safety Guidance</h3>
                  <p className="report-text">
                    {typeof report.student_safety_guidance === 'string'
                      ? report.student_safety_guidance
                      : JSON.stringify(report.student_safety_guidance, null, 2)}
                  </p>
                </>
              )}

              <div className="report-disclaimer">
                <strong>Important Disclaimer</strong>
                <p>
                  {report.important_disclaimer ||
                    'This is a preliminary assessment, not proof that an internship is genuine or fraudulent. Independently verify the company and recruiter before proceeding.'}
                </p>
              </div>

              <div className="report-buttons">
                <button
                  className="report-button download-pdf-button"
                  onClick={downloadReportPDF}
                >
                  ↓ Download PDF Report
                </button>

                <button
                  className="report-button"
                  onClick={() => setSelectedReport(null)}
                >
                  Close Full Report
                </button>
              </div>
            </div>
          </section>
        )}

        <section className="small-card safety-card" id="safety">
          <div className="small-card-icon">♡</div>
          <h3>Student Safety Reminder</h3>
          <p>
            Never pay registration or security fees without independent
            verification. Never share passwords, OTPs or banking credentials.
          </p>
        </section>

        <footer>
          KAVACH © 2026
          <span>BUILT FOR SAFER OPPORTUNITIES</span>
        </footer>
      </main>
    </div>
  )
}

export default App
