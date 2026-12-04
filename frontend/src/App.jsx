
import { useEffect, useState } from "react";
import { testBackend } from "./lib/api";

function App() {
  const [status, setStatus] = useState("Connecting to backend...");

  useEffect(() => {
    testBackend()
      .then((message) => setStatus(message))
      .catch(() => setStatus("Backend connection failed!"));
  }, []);

  return (
    <div style={{ padding: "30px", fontFamily: "Arial" }}>
      <h1>BikriBook</h1>
      <h2>Backend Connection Test</h2>
      <p>{status}</p>
    </div>
  );
}

export default App;
