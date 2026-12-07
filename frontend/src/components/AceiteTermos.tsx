import { CampoErro } from './CampoErro';

// Caixa obrigatória do cadastro e do aceite de convite de equipe (LGPD). Os
// links abrem em outra aba para a pessoa não perder o que já digitou.
export function AceiteTermos({ marcado, onChange, erro }: {
  marcado: boolean;
  onChange: (marcado: boolean) => void;
  erro?: string;
}) {
  return (
    <div className="aceite-termos">
      <label className="aceite-termos-label">
        <input
          type="checkbox"
          checked={marcado}
          onChange={e => onChange(e.target.checked)}
          aria-invalid={Boolean(erro)}
        />
        <span>
          Li e aceito os{' '}
          <a href="/termos" target="_blank" rel="noopener">Termos de uso</a> e a{' '}
          <a href="/privacidade" target="_blank" rel="noopener">Política de privacidade</a>.
        </span>
      </label>
      <CampoErro mensagem={erro} />
    </div>
  );
}
