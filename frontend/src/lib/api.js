
const API_BASE_URL = "http://localhost:8081";

export async function testBackend() {
  const response = await fetch(`${API_BASE_URL}/api/test`);

  if (!response.ok) {
    throw new Error("Backend connection failed");
  }

  return response.text();
}
