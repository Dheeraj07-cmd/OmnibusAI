import { GoogleLogin } from '@react-oauth/google';

export default function GoogleAuthButton({ onCredential, onError, text = 'continue_with' }) {
  if (!import.meta.env.VITE_GOOGLE_CLIENT_ID) return null;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center gap-3 text-xs text-neutral-400 font-medium">
        <div className="h-px flex-1 bg-neutral-200 dark:bg-neutral-800" />
        OR
        <div className="h-px flex-1 bg-neutral-200 dark:bg-neutral-800" />
      </div>
      <div className="flex justify-center">
        <GoogleLogin
          onSuccess={(res) => onCredential(res.credential)}
          onError={onError}
          text={text}
          shape="pill"
          theme="outline"
        />
      </div>
    </div>
  );
}