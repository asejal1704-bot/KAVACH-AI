


const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  "https://kavach-backend-utv7.onrender.com";

export async function analyzeInternship(internshipData) {
  const response = await fetch(`${API_BASE_URL}/analyze`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(internshipData),
  });

  const result = await response.json();

  if (!response.ok) {
    throw new Error(
      result.detail || "Unable to analyse this internship."
    );
  }

  return result;
}

export async function getScanHistory() {
  const response = await fetch(`${API_BASE_URL}/history`);

  if (!response.ok) {
    throw new Error("Unable to load scan history.");
  }

  return await response.json();
}

export async function getScanReport(scanId) {
  const response = await fetch(
    `${API_BASE_URL}/history/${scanId}`
  );

  const result = await response.json();

  if (!response.ok) {
    throw new Error(
      result.detail || "Unable to load scan report."
    );
  }

  return result;
}
