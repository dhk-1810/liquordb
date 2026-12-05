import { useEffect, useRef, useState } from 'react';
import { BrowserRouter, Routes, Route, Link, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import './i18n';
import Home from './pages/Home';
import SignUp from './pages/SignUp';
import SignIn from './pages/SignIn';
import LiquorsExplore from './pages/LiquorsExplore';
import NoticesList from './pages/NoticesList';
import NoticeDetail from './pages/NoticeDetail';
import LiquorDetail from './pages/LiquorDetail';
import ReviewWrite from './pages/ReviewWrite';
import MyPage from './pages/MyPage';
import MyActivityList from './pages/MyActivityList';
import FindPassword from './pages/FindPassword';
import ResetPassword from './pages/ResetPassword';
import Withdraw from './pages/Withdraw';
import Admin from './pages/Admin';
import NotificationDropdown from './components/NotificationDropdown';
import ChatbotWidget from './components/ChatbotWidget';
import { fetchAuthToken } from './utils/auth';

function LanguageToggle() {
  const { i18n } = useTranslation();
  const currentLang = i18n.language;

  const toggle = () => {
    const next = currentLang === 'ko' ? 'en' : 'ko';
    i18n.changeLanguage(next);
    localStorage.setItem('i18n_lang', next);
  };

  return (
    <button
      onClick={toggle}
      title="언어 변경 / Change Language"
      className="flex items-center gap-1.5 px-3 py-1.5 rounded-full border border-slate-200 bg-slate-50 hover:bg-amber-50 hover:border-amber-300 text-slate-600 hover:text-amber-700 transition-all duration-200 text-sm font-bold select-none"
    >
      <svg className="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
          d="M3 5h12M9 3v2m1.048 9.5A18.022 18.022 0 016.412 9m6.088 9h7M11 21l5-10 5 10M12.751 5C11.783 10.77 8.07 15.61 3 18.129" />
      </svg>
      <span>{currentLang === 'ko' ? 'KO' : 'EN'}</span>
      <span className="text-slate-300">|</span>
      <span className="text-slate-400">{currentLang === 'ko' ? 'EN' : 'KO'}</span>
    </button>
  );
}

function AppContent() {
  const [user, setUser] = useState(null);
  const [profileImageUrl, setProfileImageUrl] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [isChatOpen, setIsChatOpen] = useState(false);
  const [showChatbotButton, setShowChatbotButton] = useState(() => {
    return localStorage.getItem('show_chatbot_button') !== 'false';
  });
  const [isProfileMenuOpen, setIsProfileMenuOpen] = useState(false);
  const profileMenuRef = useRef(null);
  const location = useLocation();
  const { t } = useTranslation();

  const toggleChatbotButton = () => {
    setShowChatbotButton((prev) => {
      const next = !prev;
      localStorage.setItem('show_chatbot_button', String(next));
      return next;
    });
  };

  useEffect(() => {
    const handleClickOutside = (e) => {
      if (profileMenuRef.current && !profileMenuRef.current.contains(e.target)) {
        setIsProfileMenuOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const isAdmin = user?.role === 'ADMIN';
  const isAdminActive = location.pathname.startsWith('/admin');
  const isHomeActive = location.pathname === '/';
  const isLiquorsActive = location.pathname.startsWith('/liquors');
  const isNoticesActive = location.pathname.startsWith('/notices');
  const isMyPageActive = location.pathname.startsWith('/mypage');

  useEffect(() => {
    const checkAuth = async () => {
      // Avoid hitting token-refresh for anonymous visitors
      if (localStorage.getItem('isLoggedIn') !== 'true') {
        setAuthLoading(false);
        return;
      }

      try {
        const jwtData = await fetchAuthToken();
        if (jwtData) {
          setUser(jwtData.user);
          
          if (jwtData.user) {
            const url = jwtData.user.profileImageUrl;
            setProfileImageUrl(url && !url.includes('default-profile') ? url : '/default-avatar.svg');
          }
        } else {
          setUser(null);
        }
      } catch (err) {
        console.error('Auth check failed:', err);
      } finally {
        setAuthLoading(false);
      }
    };

    checkAuth();
  }, [location.pathname]);

  const handleSignOut = async () => {
    try {
      await fetch('/api/auth/logout', { method: 'POST' });
    } catch (e) {
      console.error('Logout failed:', e);
    } finally {
      localStorage.removeItem('isLoggedIn');
      setUser(null);
      window.location.href = '/';
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 font-sans text-slate-900 pb-12 overflow-x-hidden flex flex-col">
      {/* Header */}
      <header className="bg-white/80 backdrop-blur-md border-b border-slate-200 sticky top-0 z-50 shadow-sm transition-all duration-300">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-4">
          <div className="flex items-center justify-between">
            <Link to="/" className="text-2xl font-bold tracking-tight text-slate-900 flex items-center gap-2 hover:scale-105 transition-transform cursor-pointer">
              <span className="text-amber-500 text-3xl drop-shadow-sm">🥃</span> LiquorDB
            </Link>
            
            <div className="flex items-center text-sm font-medium text-slate-600">
              <div className="hidden sm:flex items-center gap-6">
                {isAdmin && (
                  <Link to="/admin" className={`transition-colors font-semibold ${isAdminActive ? 'text-amber-600 font-bold' : 'text-slate-600 hover:text-amber-600'}`}>{t('nav.admin')}</Link>
                )}
                <Link to="/" className={`transition-colors font-semibold ${isHomeActive ? 'text-amber-600 font-bold' : 'text-slate-600 hover:text-amber-600'}`}>{t('nav.home')}</Link>
                <Link to="/liquors" className={`transition-colors font-semibold ${isLiquorsActive ? 'text-amber-600 font-bold' : 'text-slate-600 hover:text-amber-600'}`}>{t('nav.liquors')}</Link>
                <Link to="/notices" className={`transition-colors font-semibold ${isNoticesActive ? 'text-amber-600 font-bold' : 'text-slate-600 hover:text-amber-600'}`}>{t('nav.notices')}</Link>
              </div>
              <div className="flex items-center gap-3 ml-4 pl-4 sm:ml-6 sm:pl-6 border-l border-slate-200">
                <LanguageToggle />
                {authLoading ? (
                  <div className="w-10 h-10 rounded-full bg-slate-200 animate-pulse"></div>
                ) : user ? (
                  <>
                    <div className="relative" ref={profileMenuRef}>
                      <button
                        type="button"
                        onClick={() => setIsProfileMenuOpen((prev) => !prev)}
                        className="focus:outline-none flex items-center justify-center transform hover:scale-105 transition-transform cursor-pointer"
                        title={user.username}
                      >
                        <img
                          src={profileImageUrl || '/default-avatar.svg'}
                          alt={user.username}
                          className={`w-10 h-10 rounded-full object-cover border-2 shadow-sm transition-colors bg-white ${
                            isMyPageActive || isProfileMenuOpen ? 'border-amber-500' : 'border-white hover:border-amber-400'
                          }`}
                        />
                      </button>

                      {isProfileMenuOpen && (
                        <div className="absolute right-0 mt-2 w-60 bg-white rounded-2xl shadow-xl border border-slate-200 py-2 z-50 animate-fade-in">
                          <div className="px-4 py-2.5 border-b border-slate-100">
                            <p className="text-sm font-bold text-slate-900 truncate">{user.username}</p>
                            {user.email && <p className="text-xs text-slate-400 truncate">{user.email}</p>}
                          </div>

                          <div className="py-1">
                            <Link
                              to="/mypage"
                              onClick={() => setIsProfileMenuOpen(false)}
                              className="flex items-center gap-2.5 px-4 py-2 text-sm text-slate-700 hover:bg-amber-50 hover:text-amber-700 transition-colors"
                            >
                              <span>👤</span>
                              <span>{t('nav.myPage')}</span>
                            </Link>

                            <button
                              type="button"
                              onClick={() => {
                                setIsChatOpen(true);
                                setIsProfileMenuOpen(false);
                              }}
                              className="w-full flex items-center gap-2.5 px-4 py-2 text-sm text-slate-700 hover:bg-amber-50 hover:text-amber-700 transition-colors cursor-pointer text-left"
                            >
                              <span>🥃</span>
                              <span>{t('nav.openChatbot')}</span>
                            </button>

                            <div className="flex items-center justify-between px-4 py-2 text-sm text-slate-700">
                              <span className="select-none">{t('nav.showChatbotButton')}</span>
                              <button
                                type="button"
                                role="switch"
                                aria-checked={showChatbotButton}
                                onClick={toggleChatbotButton}
                                className={`relative inline-flex h-5 w-9 shrink-0 items-center rounded-full transition-colors cursor-pointer ${
                                  showChatbotButton ? 'bg-amber-500' : 'bg-slate-300'
                                }`}
                              >
                                <span
                                  className={`inline-block h-3.5 w-3.5 transform rounded-full bg-white shadow transition-transform ${
                                    showChatbotButton ? 'translate-x-4.5' : 'translate-x-1'
                                  }`}
                                />
                              </button>
                            </div>
                          </div>
                        </div>
                      )}
                    </div>
                    <NotificationDropdown />
                    <button onClick={handleSignOut} className="hover:text-amber-600 transition-colors font-semibold ml-2">
                      {t('nav.signOut')}
                    </button>
                  </>
                ) : (
                  <>
                    <Link to="/signin" className="hover:text-amber-600 transition-colors font-semibold">{t('nav.signIn')}</Link>
                    <Link to="/signup" className="bg-amber-500 hover:bg-amber-600 text-white px-5 py-2.5 rounded-full font-semibold transition-all shadow-sm shadow-amber-500/20 ml-1 hover:-translate-y-0.5">{t('nav.signUp')}</Link>
                  </>
                )}
              </div>
            </div>
          </div>
        </div>
      </header>

      {/* Main Content Area */}
      <main className="flex-grow">
        <Routes>
          <Route path="/" element={<Home />} />
          {isAdmin && <Route path="/admin" element={<Admin />} />}
          <Route path="/signup" element={<SignUp />} />
          <Route path="/signin" element={<SignIn />} />
          <Route path="/liquors" element={<LiquorsExplore />} />
          <Route path="/liquors/:id" element={<LiquorDetail />} />
          <Route path="/liquors/:id/reviews/new" element={<ReviewWrite />} />
          <Route path="/notices" element={<NoticesList />} />
          <Route path="/notices/:id" element={<NoticeDetail />} />
          <Route path="/mypage" element={<MyPage />} />
          <Route path="/mypage/:category" element={<MyActivityList />} />
          <Route path="/find-password" element={<FindPassword />} />
          <Route path="/reset-password/:token" element={<ResetPassword />} />
          <Route path="/withdraw" element={<Withdraw />} />
        </Routes>
      </main>

      <ChatbotWidget
        user={user}
        isOpen={isChatOpen}
        onOpenChange={setIsChatOpen}
        showFloatingButton={showChatbotButton}
      />

      <style>{`
        @keyframes fadeInUp {
          from {
            opacity: 0;
            transform: translateY(20px);
          }
          to {
            opacity: 1;
            transform: translateY(0);
          }
        }
        .animate-fade-in-up {
          animation: fadeInUp 0.6s cubic-bezier(0.16, 1, 0.3, 1) forwards;
          opacity: 0;
        }
        @keyframes fadeIn {
          from { opacity: 0; }
          to { opacity: 1; }
        }
        @keyframes scaleUp {
          from { transform: scale(0.95); opacity: 0; }
          to { transform: scale(1); opacity: 1; }
        }
        .animate-fade-in {
          animation: fadeIn 0.2s ease-out forwards;
        }
        .animate-scale-up {
          animation: scaleUp 0.2s cubic-bezier(0.34, 1.56, 0.64, 1) forwards;
        }
      `}</style>
    </div>
  );
}

function App() {
  return (
    <BrowserRouter>
      <AppContent />
    </BrowserRouter>
  );
}

export default App;
