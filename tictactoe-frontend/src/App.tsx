import { useEffect, useState, type FormEvent } from 'react';
import { GoogleOAuthProvider, googleLogout, useGoogleLogin } from '@react-oauth/google';
import { authApi, gameApi, type AuthResult, type Game, type User } from './api';

type AuthMode = 'signin' | 'signup';
type StoredSession = { token: string; user: User };

const sessionKey = 'little-squares-session';
const googleClientId = import.meta.env.VITE_GOOGLE_CLIENT_ID;

function readSession(): StoredSession | null {
  try {
    const value = localStorage.getItem(sessionKey);
    return value ? (JSON.parse(value) as StoredSession) : null;
  } catch {
    localStorage.removeItem(sessionKey);
    return null;
  }
}

export default function App() {
  const content = <AppContent />;
  return googleClientId ? (
    <GoogleOAuthProvider clientId={googleClientId}>{content}</GoogleOAuthProvider>
  ) : content;
}

function AppContent() {
  const [session, setSession] = useState<StoredSession | null>(readSession);
  const [mode, setMode] = useState<AuthMode>('signin');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [games, setGames] = useState<Game[]>([]);
  const [currentGame, setCurrentGame] = useState<Game | null>(null);

  useEffect(() => {
    if (!session) return;
    gameApi
      .list(session.token)
      .then(setGames)
      .catch((cause: Error) => setError(cause.message));
  }, [session]);

  async function completeLogin(result: AuthResult) {
    const next = { token: result.token, user: result.user };
    localStorage.setItem(sessionKey, JSON.stringify(next));
    setSession(next);
    setError('');
  }

  async function submitCredentials(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError('');
    const data = new FormData(event.currentTarget);
    try {
      const email = String(data.get('email') ?? '').trim();
      const password = String(data.get('password') ?? '');
      const result =
        mode === 'signup'
          ? await authApi.signup(
              String(data.get('displayName') ?? '').trim(),
              email,
              password,
            )
          : await authApi.signin(email, password);
      await completeLogin(result);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Sign-in failed.');
    } finally {
      setBusy(false);
    }
  }

  async function signInWithGoogle(idToken: string) {
    setBusy(true);
    setError('');
    try {
      await completeLogin(await authApi.googleSso(idToken));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Google sign-in failed.');
    } finally {
      setBusy(false);
    }
  }

  async function startGame() {
    if (!session) return;
    setBusy(true);
    setError('');
    try {
      const game = await gameApi.start(session.token);
      setCurrentGame(game);
      setGames((previous) => [game, ...previous]);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not start a game.');
    } finally {
      setBusy(false);
    }
  }

  async function play(cell: number) {
    if (!session || !currentGame || currentGame.board[cell] !== '.') return;
    setBusy(true);
    setError('');
    try {
      const updated = await gameApi.move(session.token, currentGame.id, cell);
      setCurrentGame(updated);
      setGames((previous) =>
        previous.map((game) => (game.id === updated.id ? updated : game)),
      );
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Could not play that move.');
    } finally {
      setBusy(false);
    }
  }

  function signOut() {
    localStorage.removeItem(sessionKey);
    googleLogout();
    setSession(null);
    setMode('signin');
    setBusy(false);
    setGames([]);
    setCurrentGame(null);
    setError('');
  }

  if (session) {
    return (
      <main className="game-shell">
        <header className="topbar">
          <a className="brand" href="#" aria-label="Little Squares home">
            <span className="brand-mark">✳</span> little squares
          </a>
          <div className="account">
            <span className="avatar">{session.user.displayName.charAt(0).toUpperCase()}</span>
            <span>{session.user.displayName}</span>
            <button className="text-button" onClick={signOut}>Sign out</button>
          </div>
        </header>
        <section className="welcome">
          <p className="eyebrow">YOUR GAME ROOM</p>
          <h1>Good to see you, {session.user.displayName.split(' ')[0]}.</h1>
          <p>One little grid. Nine little squares. Your move.</p>
        </section>
        <section className="play-layout">
          <div className="play-card">
            <div className="card-heading">
              <div>
                <p className="eyebrow">QUICK MATCH</p>
                <h2>{currentGame ? 'Your turn' : 'Ready when you are'}</h2>
              </div>
              {currentGame && (
                <span className={`status ${currentGame.status !== 'ACTIVE' ? 'finished' : ''}`}>
                  {gameStatus(currentGame.status)}
                </span>
              )}
            </div>
            {currentGame ? (
              <>
                <div className="board" role="grid" aria-label="Tic Tac Toe board">
                  {Array.from(currentGame.board).map((mark, index) => (
                    <button
                      className={`square ${mark === 'X' ? 'cross' : mark === 'O' ? 'nought' : ''}`}
                      key={index}
                      role="gridcell"
                      aria-label={mark === '.' ? `Empty square ${index + 1}` : `${mark} at square ${index + 1}`}
                      disabled={busy || mark !== '.' || currentGame.status !== 'ACTIVE'}
                      onClick={() => play(index)}
                    >
                      {mark === '.' ? '' : mark}
                    </button>
                  ))}
                </div>
                {currentGame.status !== 'ACTIVE' && (
                  <button className="secondary-button replay" onClick={startGame} disabled={busy}>
                    Play again <span aria-hidden="true">↗</span>
                  </button>
                )}
              </>
            ) : (
              <div className="empty-board">
                <span aria-hidden="true">✳</span>
                <p>Your next favorite rematch starts here.</p>
                <button className="primary-button" onClick={startGame} disabled={busy}>
                  Start a game <span aria-hidden="true">↗</span>
                </button>
              </div>
            )}
          </div>
          <aside className="history-card">
            <p className="eyebrow">RECENT GAMES</p>
            <h2>Your little streak</h2>
            {games.length === 0 ? (
              <p className="muted">No games yet. Your first one is just a tap away.</p>
            ) : (
              <ul className="history-list">
                {games.slice(0, 5).map((game) => (
                  <li key={game.id}>
                    <span className="history-icon">✳</span>
                    <span>{gameStatus(game.status)}</span>
                    <span className="history-mark">{game.board.includes('X') ? 'X' : '—'}</span>
                  </li>
                ))}
              </ul>
            )}
          </aside>
        </section>
        {error && <p className="toast error" role="alert">{error}</p>}
      </main>
    );
  }

  return (
    <main className="auth-shell">
      <section className="auth-intro">
        <a className="brand" href="#">
          <span className="brand-mark">✳</span> little squares
        </a>
        <div className="intro-copy">
          <p className="eyebrow">A LITTLE FRIENDLY COMPETITION</p>
          <h1>Good things<br />come in <em>threes.</em></h1>
          <p className="intro-description">
            Your next favorite game is just nine squares away. Come on in.
          </p>
          <div className="decorative-board" aria-hidden="true">
            <span className="decor-x">×</span><span></span><span className="decor-o">○</span>
            <span></span><span className="decor-x">×</span><span></span>
            <span className="decor-o">○</span><span></span><span></span>
          </div>
        </div>
        <p className="intro-footer">A small game for a little break.</p>
      </section>
      <section className="auth-panel">
        <div className="auth-card">
          <div className="mobile-brand brand">
            <span className="brand-mark">✳</span> little squares
          </div>
          <p className="eyebrow">WELCOME TO THE GAME ROOM</p>
          <h2>{mode === 'signin' ? 'Pick up where you left off.' : 'Make yourself at home.'}</h2>
          <p className="auth-subtitle">
            {mode === 'signin' ? 'Sign in for your next little match.' : 'Create an account to save your games.'}
          </p>
          <div className="mode-tabs" role="tablist">
            <button
              className={mode === 'signin' ? 'selected' : ''}
              role="tab"
              aria-selected={mode === 'signin'}
              onClick={() => { setMode('signin'); setError(''); }}
            >Sign in</button>
            <button
              className={mode === 'signup' ? 'selected' : ''}
              role="tab"
              aria-selected={mode === 'signup'}
              onClick={() => { setMode('signup'); setError(''); }}
            >Create account</button>
          </div>
          <form onSubmit={submitCredentials}>
            {mode === 'signup' && (
              <label>
                Your name
                <input name="displayName" autoComplete="name" placeholder="How should we call you?" required minLength={2} maxLength={80} />
              </label>
            )}
            <label>
              Email address
              <input name="email" type="email" autoComplete="email" placeholder="you@example.com" required maxLength={254} />
            </label>
            <label>
              Password
              <input name="password" type="password" autoComplete={mode === 'signup' ? 'new-password' : 'current-password'} placeholder="At least 8 characters" required minLength={8} maxLength={72} />
            </label>
            {error && <p className="form-error" role="alert">{error}</p>}
            <button className="primary-button full-width" type="submit" disabled={busy}>
              {busy ? 'One moment…' : mode === 'signin' ? 'Sign in' : 'Create my account'}
              <span aria-hidden="true">↗</span>
            </button>
          </form>
          <div className="divider"><span>OR</span></div>
          {googleClientId ? (
            <GoogleSignInButton
              busy={busy}
              onSuccess={(accessToken) => void signInWithGoogle(accessToken)}
              onError={(message) => setError(message)}
            />
          ) : (
            <button
              className="sso-button"
              onClick={() => setError('Google sign-in is not configured. Set GOOGLE_CLIENT_ID in .env, then rebuild the app.')}
              disabled={busy}
            >
              <GoogleMark /> Continue with Google
            </button>
          )}
          {!googleClientId && (
            <p className="auth-hint">
              Set GOOGLE_CLIENT_ID in the root .env, then rebuild the Docker app to enable Google sign-in.
            </p>
          )}
          <p className="auth-switch">
            {mode === 'signin' ? 'New around here?' : 'Already have an account?'}{' '}
            <button onClick={() => { setMode(mode === 'signin' ? 'signup' : 'signin'); setError(''); }}>
              {mode === 'signin' ? 'Create an account' : 'Sign in'}
            </button>
          </p>
          <p className="privacy-note">By continuing, you agree to keep the game friendly.</p>
        </div>
      </section>
    </main>
  );
}

function gameStatus(status: Game['status']): string {
  switch (status) {
    case 'ACTIVE': return 'In progress';
    case 'X_WON': return 'You won!';
    case 'O_WON': return 'Computer won';
    case 'DRAW': return 'A draw';
  }
}

function GoogleMark() {
  return <span className="google-mark" aria-hidden="true">G</span>;
}

function GoogleSignInButton({
  busy,
  onSuccess,
  onError,
}: {
  busy: boolean;
  onSuccess: (accessToken: string) => void;
  onError: (message: string) => void;
}) {
  const signIn = useGoogleLogin({
    flow: 'implicit',
    scope: 'openid email profile',
    prompt: 'select_account',
    include_granted_scopes: false,
    onSuccess: (result) => onSuccess(result.access_token),
    onError: () => onError('Google sign-in failed. Please try again.'),
    onNonOAuthError: () => onError('Google sign-in was cancelled or could not open.'),
  });

  return (
    <button
      className="sso-button"
      type="button"
      onClick={() => signIn({ prompt: 'select_account' })}
      disabled={busy}
    >
      <GoogleMark /> {busy ? 'Signing in with Google…' : 'Continue with Google'}
    </button>
  );
}

