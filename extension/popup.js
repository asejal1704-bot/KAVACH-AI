const API_URL = "http://127.0.0.1:8000/health";

document.addEventListener("DOMContentLoaded", async () => {
    const statusElement = document.getElementById("backend-status");
    const descriptionElement = document.getElementById("backend-description");

    try {
        const response = await fetch(API_URL);

        if (!response.ok) {
            throw new Error("Backend unavailable");
        }

        const data = await response.json();

        if (data.status === "healthy") {
            statusElement.textContent = "● BACKEND CONNECTED";
            statusElement.className = "status-online";

            descriptionElement.textContent =
                "KAVACH security service is running. Internship links can be scanned.";
        } else {
            throw new Error("Unexpected backend status");
        }

    } catch (error) {
        statusElement.textContent = "● BACKEND OFFLINE";
        statusElement.className = "status-offline";

        descriptionElement.textContent =
            "KAVACH backend is unavailable. Start the backend to scan internship links.";
    }
});
