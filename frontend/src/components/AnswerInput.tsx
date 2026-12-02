import { useEffect, useState } from 'react';
import type { ClipboardEvent, DragEvent, KeyboardEvent } from 'react';
import { useAudioRecorder } from '../hooks/useAudioRecorder';
import { useSinaisIntegridade } from '../hooks/useSinaisIntegridade';
import { pararFala } from '../lib/voz';
import type { SinaisIntegridade } from '../types/interview';
import { interviewApi } from '../api/interviewApi';
import { apagarRascunho, lerRascunho, salvarRascunho } from '../lib/rascunho';

function MicIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
      <rect x="9" y="3" width="6" height="11" rx="3" stroke="currentColor" strokeWidth="1.8" />
      <path d="M6 11a6 6 0 0 0 12 0M12 17v4" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

function StopIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
      <rect x="5" y="5" width="14" height="14" rx="3" />
    </svg>
  );
}

// `questionId`: o rascunho é por pergunta, e o chat remonta este componente a
// cada pergunta nova (key). Enviar limpa o campo, mas não apaga o rascunho: se a
// página recarregar antes de a resposta chegar ao servidor, a pergunta continua
// pendente e o texto volta.
//
// `protegido` (teste de empresa): colar e arrastar texto ficam bloqueados, e os
// sinais de integridade (ver useSinaisIntegridade) vão junto da resposta.
export function AnswerInput({
  questionId,
  disabled,
  protegido = false,
  onSubmit,
}: {
  questionId?: string;
  disabled: boolean;
  protegido?: boolean;
  onSubmit: (texto: string, integridade?: SinaisIntegridade) => void;
}) {
  const chaveRascunho = `resposta:${questionId}`;
  const [texto, setTexto] = useState(() => (questionId && lerRascunho<string>(chaveRascunho)) || '');
  const [transcrevendo, setTranscrevendo] = useState(false);
  const [erroAudio, setErroAudio] = useState<string | null>(null);
  const [avisoColar, setAvisoColar] = useState(false);
  const sinais = useSinaisIntegridade(questionId, protegido && !disabled);

  function bloquearColagem(e: ClipboardEvent<HTMLTextAreaElement> | DragEvent<HTMLTextAreaElement>) {
    if (!protegido) return;
    e.preventDefault();
    sinais.registrarColagem();
    setAvisoColar(true);
  }

  // Resposta por voz: grava no navegador (MediaRecorder), manda pro backend
  // transcrever (POST /interviews/transcribe) e ANEXA o texto ao campo — voz é
  // um atalho pra digitação, não um envio à parte. O candidato revisa antes de
  // enviar de fato.
  const { supported, recording, error: erroGravacao, start, stop } = useAudioRecorder({
    onRecordingComplete: async (blob) => {
      setTranscrevendo(true);
      setErroAudio(null);
      try {
        const transcrito = await interviewApi.transcribe(blob);
        if (transcrito) {
          setTexto(prev => (prev.trim() ? `${prev.trimEnd()} ${transcrito}` : transcrito));
        }
      } catch {
        setErroAudio('Não foi possível transcrever o áudio. Tente de novo ou digite a resposta.');
      } finally {
        setTranscrevendo(false);
      }
    },
  });

  useEffect(() => {
    if (questionId && texto) salvarRascunho(chaveRascunho, texto);
  }, [questionId, chaveRascunho, texto]);

  function alterarTexto(novo: string) {
    setTexto(novo);
    if (!novo) apagarRascunho(chaveRascunho);
  }

  function submit() {
    const trimmed = texto.trim();
    if (!trimmed || disabled || transcrevendo) return;
    if (recording) stop();
    pararFala();
    if (protegido) onSubmit(trimmed, sinais.coletar());
    else onSubmit(trimmed);
    setTexto('');
  }

  function handleKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    // Enter envia, Shift+Enter quebra linha — convenção padrão de chat.
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      submit();
    }
  }

  // Se o campo for travado no meio da gravação (avaliação / próxima pergunta
  // carregando), para de gravar.
  useEffect(() => {
    if (disabled && recording) stop();
  }, [disabled, recording, stop]);

  const microfoneOcupado = disabled || transcrevendo;
  const aviso = erroAudio ?? erroGravacao
    ?? (avisoColar ? 'Colar texto está desativado neste teste. Digite ou grave sua resposta.' : null);

  return (
    <div className="answer-input">
      {aviso && <p className="answer-input-aviso" role="alert">{aviso}</p>}
      <div className="answer-input-row">
        <textarea
          value={texto}
          onChange={e => alterarTexto(e.target.value)}
          onKeyDown={handleKeyDown}
          onPaste={bloquearColagem}
          onDrop={bloquearColagem}
          aria-label="Sua resposta"
          disabled={disabled}
          placeholder={
            transcrevendo ? 'Transcrevendo o áudio...' : disabled ? 'Aguarde...' : 'Digite ou grave sua resposta...'
          }
          rows={3}
        />
        {supported && (
          <button
            type="button"
            className={`mic-button${recording ? ' mic-listening' : ''}`}
            // Para a leitura da pergunta antes de gravar: senão o microfone capta a voz.
            onClick={() => { if (recording) stop(); else { pararFala(); start(); } }}
            disabled={microfoneOcupado}
            aria-pressed={recording}
            aria-label={recording ? 'Parar e transcrever' : 'Gravar resposta por voz'}
            title={
              transcrevendo
                ? 'Transcrevendo...'
                : recording
                  ? 'Gravando... clique para parar e transcrever'
                  : 'Gravar por voz'
            }
          >
            {recording ? <StopIcon /> : <MicIcon />}
          </button>
        )}
        <button
          onClick={submit}
          disabled={disabled || transcrevendo || !texto.trim()}
          aria-label="Enviar resposta"
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <path d="M4 12l16-7-6 16-2.5-6.5L4 12z" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" strokeLinecap="round" />
          </svg>
        </button>
      </div>
    </div>
  );
}
