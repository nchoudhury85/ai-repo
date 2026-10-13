import "./auth.css";

function Sparkline() {
  return (
    <svg width="220" height="72" viewBox="0 0 220 72" fill="none" aria-hidden="true">
      <polyline
        points="0,56 30,48 55,52 80,30 105,38 130,18 155,24 180,10 220,14"
        stroke="var(--sage-600)"
        strokeWidth="2"
      />
      <circle cx="220" cy="14" r="3.5" fill="var(--gold-500)" />
    </svg>
  );
}

export default function AuthLayout({ headline, subhead, children }) {
  return (
    <div className="auth-layout">
      <div className="auth-hero">
        <div className="auth-hero-mark">Ledger</div>

        <div className="auth-hero-body">
          <h1 className="auth-hero-headline">{headline}</h1>
          <p className="auth-hero-sub">{subhead}</p>

          <div className="auth-hero-chart">
            <Sparkline />
            <p className="auth-hero-chart-caption">Net worth, last 90 days — sample account</p>
          </div>
        </div>

        <p className="auth-hero-footnote">Bank-level encryption on every connection.</p>
      </div>

      <div className="auth-panel">
        <div className="auth-form-wrap">{children}</div>
      </div>
    </div>
  );
}
