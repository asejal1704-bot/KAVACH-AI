
const API_URL = "http://127.0.0.1:8000/analyze";

chrome.runtime.onMessage.addListener((message, sender, sendResponse) => {
  if (message.type !== "KAVACH_SCAN_LINK") {
    return;
  }

  scanLink(message.url, message.linkText)
    .then((result) => sendResponse(result))
    .catch((error) => {
      sendResponse({
        success: false,
        error: error.message || "Unable to connect to KAVACH backend."
      });
    });

  return true;
});

async function scanLink(url, linkText) {
  const response = await fetch(API_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      url: url,
      company_name: "",
      internship_role: "",
      offer_text: linkText || "",
      recruiter_details: "",
      recruiter_name: "",
      recruiter_email: "",
      contact_info: ""
    })
  });

  if (!response.ok) {
    throw new Error("Backend returned an error: " + response.status);
  }

  const data = await response.json();

  return {
    success: true,
    data: data
  };
}
