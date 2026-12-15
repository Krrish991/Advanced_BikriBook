import { useEffect, useRef } from "react";

const CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID || "";

export default function GoogleButton({ onCredential, text = "continue_with", disabled = false }) {
  const buttonRef = useRef(null);

  useEffect(() => {
    if (!CLIENT_ID || !buttonRef.current) return;
    let cancelled = false;
    const render = () => {
      if (cancelled || !window.google?.accounts?.id || !buttonRef.current) return;
      window.google.accounts.id.initialize({
        client_id: CLIENT_ID,
        callback: ({ credential }) => credential && onCredential(credential),
      });
      window.google.accounts.id.renderButton(buttonRef.current, {
        theme: "outline", size: "large", text, shape: "rectangular", width: 360,
      });
    };
    if (window.google?.accounts?.id) render();
    else {
      let script = document.querySelector('script[src="https://accounts.google.com/gsi/client"]');
      if (!script) {
        script = document.createElement("script");
        script.src = "https://accounts.google.com/gsi/client";
        script.async = true;
        script.defer = true;
        document.head.appendChild(script);
      }
      script.addEventListener("load", render);
    }
    return () => { cancelled = true; };
  }, [onCredential, text]);

  if (!CLIENT_ID) return <p className="google-config-note">Set VITE_GOOGLE_CLIENT_ID to enable Google sign-in.</p>;
  return <div className={disabled ? "google-button disabled" : "google-button"} ref={buttonRef} />;
}
