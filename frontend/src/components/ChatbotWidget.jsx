import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import ReactMarkdown from 'react-markdown';
import { fetchAuthToken } from '../utils/auth';

export default function ChatbotWidget({ user, isOpen, onOpenChange, showFloatingButton }) {
  const { t } = useTranslation();
  const location = useLocation();
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const [historyLoadedUserId, setHistoryLoadedUserId] = useState(null);
  const [error, setError] = useState(null);
  const bottomRef = useRef(null);
  const inputRef = useRef(null);

  const liquorMatch = location.pathname.match(/^\/liquors\/(\d+)/);
  const currentLiquorId = liquorMatch ? Number(liquorMatch[1]) : null;
  const userId = user?.id || user?.userId || user?.email || null;

  useEffect(() => {
    if (!user) {
      if (historyLoadedUserId !== null) {
        setMessages([]);
        setHistoryLoadedUserId(null);
      }
      return;
    }

    if (!isOpen || historyLoadedUserId === userId) {
      return;
    }

    let cancelled = false;
    const loadHistory = async () => {
      setLoadingHistory(true);
      setError(null);
      try {
        const authData = await fetchAuthToken();
        if (!authData?.accessToken) {
          return;
        }
        const res = await fetch('/api/chat/history', {
          headers: {
            Authorization: `Bearer ${authData.accessToken}`,
          },
        });
        if (!res.ok) {
          throw new Error('Failed to load chat history');
        }
        const data = await res.json();
        if (!cancelled) {
          setMessages(
            Array.isArray(data)
              ? data.map((item) => ({
                  id: item.id,
                  role: item.role,
                  content: item.content,
                  liquorId: item.liquorId,
                  createdAt: item.createdAt,
                }))
              : []
          );
          setHistoryLoadedUserId(userId);
        }
      } catch (err) {
        console.error('Failed to load chat history:', err);
      } finally {
        if (!cancelled) {
          setLoadingHistory(false);
        }
      }
    };

    loadHistory();
    return () => {
      cancelled = true;
    };
  }, [user, userId, isOpen, historyLoadedUserId]);

  useEffect(() => {
    if (isOpen) {
      bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, sending, isOpen]);

  useEffect(() => {
    if (isOpen) {
      setTimeout(() => inputRef.current?.focus(), 100);
    }
  }, [isOpen]);

  const handleSend = async (e) => {
    e.preventDefault();
    const trimmed = input.trim();
    if (!trimmed || sending) {
      return;
    }

    setError(null);
    setInput('');
    const tempUserMsg = {
      id: `user-${Date.now()}`,
      role: 'USER',
      content: trimmed,
      liquorId: currentLiquorId,
    };
    setMessages((prev) => [...prev, tempUserMsg]);
    setSending(true);

    try {
      const headers = { 'Content-Type': 'application/json' };
      if (user) {
        const authData = await fetchAuthToken();
        if (authData?.accessToken) {
          headers.Authorization = `Bearer ${authData.accessToken}`;
        }
      }

      const payload = {
        message: trimmed,
        ...(currentLiquorId ? { liquorId: currentLiquorId } : {}),
      };

      const res = await fetch('/api/chat', {
        method: 'POST',
        headers,
        body: JSON.stringify(payload),
      });

      if (!res.ok) {
        throw new Error(`Chat request failed (${res.status})`);
      }

      const data = await res.json();
      setMessages((prev) => [
        ...prev,
        {
          id: `assistant-${Date.now()}`,
          role: 'ASSISTANT',
          content: data.answer || '',
          sources: data.sources || [],
          liquorId: currentLiquorId,
        },
      ]);
    } catch (err) {
      console.error('Chatbot error:', err);
      setError(t('chatbot.error'));
    } finally {
      setSending(false);
    }
  };

  const handleClearHistory = async () => {
    if (messages.length === 0) return;

    if (!user) {
      setMessages([]);
      return;
    }

    if (!window.confirm(t('chatbot.clearConfirm'))) {
      return;
    }

    try {
      const authData = await fetchAuthToken();
      if (!authData?.accessToken) return;

      const res = await fetch('/api/chat/history', {
        method: 'DELETE',
        headers: {
          Authorization: `Bearer ${authData.accessToken}`,
        },
      });
      if (res.ok) {
        setMessages([]);
      }
    } catch (err) {
      console.error('Failed to clear chat history:', err);
    }
  };

  return (
    <>
      {/* Chat Window */}
      {isOpen && (
        <div className="fixed bottom-24 right-6 z-50 w-[380px] max-w-[calc(100vw-2rem)] h-[560px] max-h-[calc(100vh-8rem)] bg-white rounded-2xl shadow-2xl border border-slate-200 flex flex-col overflow-hidden animate-scale-up">
          {/* Header */}
          <div className="bg-gradient-to-r from-amber-500 to-amber-600 text-white px-4 py-3.5 flex items-center justify-between shrink-0">
            <div className="flex items-center gap-2.5">
              <div className="w-9 h-9 rounded-full bg-white/20 flex items-center justify-center text-lg">
                🥃
              </div>
              <div>
                <h3 className="font-bold text-sm leading-tight">{t('chatbot.title')}</h3>
                <p className="text-[11px] text-amber-100 leading-tight mt-0.5">{t('chatbot.subtitle')}</p>
              </div>
            </div>
            <div className="flex items-center gap-1">
              {messages.length > 0 && (
                <button
                  type="button"
                  onClick={handleClearHistory}
                  title={t('chatbot.clear')}
                  className="p-1.5 rounded-lg hover:bg-white/20 transition-colors text-white/90 hover:text-white cursor-pointer"
                >
                  <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      strokeWidth={2}
                      d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"
                    />
                  </svg>
                </button>
              )}
              <button
                type="button"
                onClick={() => onOpenChange(false)}
                aria-label="Close"
                className="p-1.5 rounded-lg hover:bg-white/20 transition-colors text-white/90 hover:text-white cursor-pointer"
              >
                <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            </div>
          </div>

          {/* Context / Guest Banners */}
          {!user && (
            <div className="bg-slate-100 border-b border-slate-200 px-3.5 py-1.5 text-[11px] text-slate-500 text-center shrink-0">
              {t('chatbot.guestNotice')}
            </div>
          )}
          {currentLiquorId && (
            <div className="bg-amber-50 border-b border-amber-200/70 px-3.5 py-1.5 text-[11px] text-amber-800 font-medium flex items-center gap-1.5 shrink-0">
              <span>🍾</span>
              <span>{t('chatbot.liquorContextBadge', { id: currentLiquorId })}</span>
            </div>
          )}

          {/* Messages */}
          <div className="flex-1 overflow-y-auto p-4 space-y-3 bg-slate-50/70">
            {loadingHistory ? (
              <div className="h-full flex items-center justify-center text-sm text-slate-400">
                {t('common.loading')}
              </div>
            ) : messages.length === 0 ? (
              <div className="h-full flex flex-col items-center justify-center text-center px-6 text-slate-500">
                <div className="w-12 h-12 rounded-full bg-amber-100 text-amber-600 flex items-center justify-center text-2xl mb-3">
                  🥂
                </div>
                <p className="font-semibold text-slate-700 text-sm">{t('chatbot.emptyTitle')}</p>
                <p className="text-xs text-slate-500 mt-1 leading-relaxed">{t('chatbot.emptyDesc')}</p>
              </div>
            ) : (
              messages.map((msg) => {
                const isUser = msg.role === 'USER';
                return (
                  <div key={msg.id} className={`flex ${isUser ? 'justify-end' : 'justify-start'}`}>
                    <div
                      className={`max-w-[85%] rounded-2xl px-3.5 py-2.5 text-sm leading-relaxed shadow-xs ${
                        isUser
                          ? 'bg-amber-500 text-white rounded-br-sm whitespace-pre-wrap'
                          : 'bg-white text-slate-800 border border-slate-200/80 rounded-bl-sm'
                      }`}
                    >
                      {isUser ? (
                        msg.content
                      ) : (
                        <div className="chatbot-markdown space-y-1.5 break-words">
                          <ReactMarkdown
                            components={{
                              p: ({ children }) => <p className="my-1 last:mb-0">{children}</p>,
                              ul: ({ children }) => <ul className="list-disc pl-4 my-1 space-y-0.5">{children}</ul>,
                              ol: ({ children }) => <ol className="list-decimal pl-4 my-1 space-y-0.5">{children}</ol>,
                              li: ({ children }) => <li className="leading-relaxed">{children}</li>,
                              strong: ({ children }) => <strong className="font-semibold text-slate-900">{children}</strong>,
                              code: ({ children }) => (
                                <code className="bg-slate-100 text-amber-800 px-1 py-0.5 rounded text-xs">
                                  {children}
                                </code>
                              ),
                              h1: ({ children }) => <h4 className="font-bold text-slate-900 mt-2 mb-1">{children}</h4>,
                              h2: ({ children }) => <h4 className="font-bold text-slate-900 mt-2 mb-1">{children}</h4>,
                              h3: ({ children }) => <h4 className="font-semibold text-slate-900 mt-1.5 mb-0.5">{children}</h4>,
                            }}
                          >
                            {msg.content}
                          </ReactMarkdown>
                        </div>
                      )}

                      {!isUser && msg.sources && msg.sources.length > 0 && (
                        <div className="mt-2 pt-2 border-t border-slate-100">
                          <p className="text-[10px] font-semibold text-slate-400 mb-1">{t('chatbot.sources')}</p>
                          <div className="flex flex-wrap gap-1">
                            {msg.sources.slice(0, 4).map((src, idx) => (
                              <span
                                key={`${src.sourceId || idx}-${idx}`}
                                title={src.snippet || src.title}
                                className="inline-flex items-center px-1.5 py-0.5 rounded bg-slate-100 text-slate-600 text-[10px] font-medium"
                              >
                                {src.docType}: {src.title?.slice(0, 18) || src.sourceId}
                              </span>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>
                  </div>
                );
              })
            )}

            {sending && (
              <div className="flex justify-start">
                <div className="bg-white border border-slate-200/80 rounded-2xl rounded-bl-sm px-3.5 py-2.5 text-xs text-slate-500 flex items-center gap-2 shadow-xs">
                  <span className="inline-block w-2 h-2 rounded-full bg-amber-500 animate-bounce" />
                  <span>{t('chatbot.thinking')}</span>
                </div>
              </div>
            )}

            {error && (
              <div className="text-xs text-red-600 bg-red-50 border border-red-200 rounded-xl px-3 py-2 text-center">
                {error}
              </div>
            )}
            <div ref={bottomRef} />
          </div>

          {/* Input */}
          <form onSubmit={handleSend} className="p-3 bg-white border-t border-slate-200 flex items-center gap-2 shrink-0">
            <input
              ref={inputRef}
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder={t('chatbot.placeholder')}
              maxLength={1000}
              disabled={sending}
              className="flex-1 text-sm bg-slate-100 border border-transparent focus:border-amber-400 focus:bg-white rounded-full px-4 py-2 outline-none transition-all disabled:opacity-60"
            />
            <button
              type="submit"
              disabled={sending || !input.trim()}
              className="bg-amber-500 hover:bg-amber-600 disabled:bg-slate-300 text-white px-4 py-2 rounded-full text-sm font-semibold transition-colors cursor-pointer disabled:cursor-not-allowed shrink-0"
            >
              {t('chatbot.send')}
            </button>
          </form>
        </div>
      )}

      {/* Floating Circular Entry Button */}
      {showFloatingButton && (
        <button
          type="button"
          onClick={() => onOpenChange(!isOpen)}
          aria-label={t('chatbot.title')}
          title={t('chatbot.title')}
          className="fixed bottom-6 right-6 z-50 w-14 h-14 rounded-full bg-amber-500 hover:bg-amber-600 text-white shadow-lg shadow-amber-500/30 flex items-center justify-center transition-all duration-200 hover:scale-105 active:scale-95 cursor-pointer"
        >
          {isOpen ? (
            <svg className="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.2} d="M6 18L18 6M6 6l12 12" />
            </svg>
          ) : (
            <svg className="w-6 h-6" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path
                strokeLinecap="round"
                strokeLinejoin="round"
                strokeWidth={2}
                d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"
              />
            </svg>
          )}
        </button>
      )}
    </>
  );
}
