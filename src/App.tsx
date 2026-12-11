import { useState, type ReactNode } from "react";

type Section = "home" | "vault" | "security";

const icons = {
  home: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z" />
    </svg>
  ),
  vault: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <rect x="4" y="10" width="16" height="11" rx="2" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3m-4 4v3" />
    </svg>
  ),
  security: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11z" />
      <path d="m9 12 2 2 4-4" />
    </svg>
  ),
  arrow: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M5 12h14m-7-7 7 7-7 7" />
    </svg>
  ),
  plus: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 5v14m-7-7h14" />
    </svg>
  ),
  lock: (
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <rect x="4" y="10" width="16" height="11" rx="2" />
      <path d="M8 10V7a4 4 0 0 1 8 0v3" />
    </svg>
  ),
};

function App() {
  const [section, setSection] = useState<Section>("home");
  const [notice, setNotice] = useState("");

  const showNativeNotice = (feature: string) => {
    setNotice(
      `${feature} depende da integração Android nativa. Ela ainda não está conectada, então nenhum aplicativo ou configuração do aparelho foi alterado.`,
    );
  };

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <a className="brand" href="#" onClick={() => setSection("home")} aria-label="Hazuni Secret - início">
          <img src="/logo.png" alt="" />
          <span>
            <strong>HAZUNI</strong>
            <small>SECRET</small>
          </span>
        </a>
        <Navigation section={section} onChange={setSection} />
        <div className="sidebar-note">
          <span className="note-icon">{icons.lock}</span>
          <p>Seu espaço pessoal, com privacidade em primeiro lugar.</p>
        </div>
        <span className="version-label">ESPAÇO PESSOAL · PRÉVIA</span>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div className="mobile-brand">
            <img src="/logo.png" alt="" />
            <span>HAZUNI <b>SECRET</b></span>
          </div>
          <div className="topbar-spacer" />
          <span className="preview-chip"><i /> Prévia do aplicativo</span>
          <button
            className="profile-button"
            type="button"
            aria-label="Configurar segurança"
            onClick={() => setSection("security")}
          >
            {icons.security}
          </button>
        </header>

        {section === "home" && (
          <HomeScreen
            onOpenVault={() => setSection("vault")}
            onConfigure={() => setSection("security")}
          />
        )}
        {section === "vault" && (
          <VaultScreen
            onAdd={() => showNativeNotice("Adicionar aplicativos")}
            onBack={() => setSection("home")}
          />
        )}
        {section === "security" && (
          <SecurityScreen onConfigure={() => showNativeNotice("Configurações de segurança")} />
        )}
      </main>

      <nav className="mobile-nav" aria-label="Navegação principal">
        <Navigation section={section} onChange={setSection} />
      </nav>

      {notice && (
        <div className="modal-backdrop" role="presentation" onMouseDown={() => setNotice("")}>
          <section
            className="notice-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="dialog-title"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <span className="dialog-icon">{icons.lock}</span>
            <h2 id="dialog-title">Integração Android necessária</h2>
            <p>{notice}</p>
            <button type="button" className="primary-button dialog-button" onClick={() => setNotice("")}>
              Entendi
            </button>
          </section>
        </div>
      )}
    </div>
  );
}

function Navigation({
  section,
  onChange,
}: {
  section: Section;
  onChange: (section: Section) => void;
}) {
  const items: { id: Section; label: string; icon: ReactNode }[] = [
    { id: "home", label: "Início", icon: icons.home },
    { id: "vault", label: "Área privada", icon: icons.vault },
    { id: "security", label: "Segurança", icon: icons.security },
  ];

  return (
    <div className="navigation-list">
      {items.map((item) => (
        <button
          className={`nav-item${section === item.id ? " active" : ""}`}
          key={item.id}
          type="button"
          aria-current={section === item.id ? "page" : undefined}
          onClick={() => onChange(item.id)}
        >
          {item.icon}
          <span>{item.label}</span>
        </button>
      ))}
    </div>
  );
}

function HomeScreen({
  onOpenVault,
  onConfigure,
}: {
  onOpenVault: () => void;
  onConfigure: () => void;
}) {
  return (
    <div className="page-content">
      <section className="welcome-row">
        <div>
          <p className="eyebrow">SEU ESPAÇO PARTICULAR</p>
          <h1>Privacidade com<br className="desktop-break" /> tranquilidade.</h1>
          <p className="welcome-copy">
            Um espaço pessoal para organizar seus aplicativos com cuidado e discrição.
          </p>
        </div>
        <div className="logo-card">
          <img src="/logo.png" alt="Logo Hazuni Secret: sua privacidade, seu espaço." />
          <span className="logo-glow" />
        </div>
      </section>

      <section className="status-card">
        <div className="status-symbol">{icons.lock}</div>
        <div className="status-copy">
          <span className="status-label">STATUS DA PROTEÇÃO</span>
          <strong>Configuração inicial</strong>
          <p>A proteção por PIN e biometria será ativada após integrar o componente Android.</p>
        </div>
        <span className="status-pill"><i /> Não ativada</span>
      </section>

      <section className="section-heading">
        <div>
          <p className="eyebrow">COMECE POR AQUI</p>
          <h2>Seu espaço, do seu jeito</h2>
        </div>
        <span className="step-count">01 <span>/ 03</span></span>
      </section>

      <div className="action-grid">
        <button className="action-card primary-card" type="button" onClick={onOpenVault}>
          <span className="action-icon lavender">{icons.vault}</span>
          <span className="action-card-text">
            <strong>Acessar área privada</strong>
            <small>Veja seus aplicativos organizados em um só lugar.</small>
          </span>
          <span className="card-arrow">{icons.arrow}</span>
        </button>
        <button className="action-card" type="button" onClick={onConfigure}>
          <span className="action-icon peach">{icons.security}</span>
          <span className="action-card-text">
            <strong>Preparar segurança</strong>
            <small>Conheça as opções de proteção deste espaço.</small>
          </span>
          <span className="card-arrow">{icons.arrow}</span>
        </button>
      </div>

      <section className="privacy-note">
        <span className="privacy-icon">{icons.security}</span>
        <p><strong>Seus dados são seus.</strong> Esta prévia não acessa nem armazena dados bancários ou credenciais.</p>
      </section>
    </div>
  );
}

function VaultScreen({ onAdd, onBack }: { onAdd: () => void; onBack: () => void }) {
  return (
    <div className="page-content subpage">
      <button className="back-link" type="button" onClick={onBack}>‹ <span>Voltar ao início</span></button>
      <p className="eyebrow">SEU ESPAÇO PARTICULAR</p>
      <h1>Área privada</h1>
      <p className="welcome-copy">Seus aplicativos selecionados ficarão organizados aqui.</p>
      <section className="empty-state">
        <span className="empty-icon">{icons.vault}</span>
        <h2>Ainda está vazia</h2>
        <p>Quando o componente Android estiver integrado, você poderá selecionar aplicativos instalados no aparelho.</p>
        <button className="primary-button" type="button" onClick={onAdd}>
          <span className="button-icon">{icons.plus}</span> Adicionar aplicativo
        </button>
        <small>Os aplicativos originais não serão clonados nem modificados.</small>
      </section>
    </div>
  );
}

function SecurityScreen({ onConfigure }: { onConfigure: () => void }) {
  return (
    <div className="page-content subpage">
      <p className="eyebrow">PROTEÇÃO E PRIVACIDADE</p>
      <h1>Segurança</h1>
      <p className="welcome-copy">Conheça as proteções previstas para o seu espaço pessoal.</p>
      <section className="security-list">
        <div className="security-row">
          <span className="security-row-icon">{icons.lock}</span>
          <span><strong>PIN pessoal</strong><small>PIN de 6 dígitos protegido pelo Android Keystore.</small></span>
          <span className="coming-soon">A preparar</span>
        </div>
        <div className="security-row">
          <span className="security-row-icon">{icons.security}</span>
          <span><strong>Impressão digital</strong><small>Autenticação processada pelo próprio Android.</small></span>
          <span className="coming-soon">A preparar</span>
        </div>
        <div className="security-row">
          <span className="security-row-icon">{icons.vault}</span>
          <span><strong>Bloqueio automático</strong><small>Bloquear novamente ao sair ou após um período.</small></span>
          <span className="coming-soon">A preparar</span>
        </div>
      </section>
      <div className="native-callout">
        <span className="callout-symbol">{icons.security}</span>
        <div>
          <strong>Recursos do aparelho ainda não conectados</strong>
          <p>PIN, biometria e controle de aplicativos exigem o componente Android nativo. Nenhuma proteção é simulada nesta interface.</p>
        </div>
      </div>
      <button className="secondary-button" type="button" onClick={onConfigure}>Sobre a configuração de segurança</button>
    </div>
  );
}

export default App;
