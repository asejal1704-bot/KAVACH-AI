
import json
import re
import socket
import ipaddress
from urllib.parse import urlparse, urljoin, urldefrag

import requests
from bs4 import BeautifulSoup


NOT_MENTIONED = "Not mentioned on webpage"

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/120.0 Safari/537.36"
    )
}

MAX_PAGES = 5
MAX_PAGE_SIZE = 2_000_000
TIMEOUT = 15
MAX_REDIRECTS = 5

SKILL_NAMES = [
    "Machine Learning", "Deep Learning", "Data Science",
    "Data Analytics", "C/C++", "C++", "C#", "Python",
    "JavaScript", "TypeScript", "Java", "SQL", "React",
    "Angular", "HTML", "CSS", "Communication",
    "Power BI", "Excel", "TensorFlow", "PyTorch",
    "Statistics", "AWS", "Azure", "Google Cloud",
    "Django", "FastAPI", "PostgreSQL", "MySQL",
    "MongoDB", "Git", "GitHub", "Problem Solving"
]

RELEVANT_LINK_WORDS = (
    "intern", "internship", "job", "career", "position",
    "opening", "opportunity", "apply", "role", "student"
)

KNOWN_COMPANIES = {
    "google.com": "Google",
    "microsoft.com": "Microsoft",
    "amazon.jobs": "Amazon",
    "amazon.com": "Amazon",
    "metacareers.com": "Meta",
    "apple.com": "Apple",
    "ibm.com": "IBM",
    "infosys.com": "Infosys",
    "tcs.com": "TCS",
    "accenture.com": "Accenture",
    "adobe.com": "Adobe",
    "nvidia.com": "NVIDIA",
    "oracle.com": "Oracle",
    "salesforce.com": "Salesforce",
}


def clean(value):
    if value is None or isinstance(value, (dict, list)):
        return ""
    return re.sub(r"\s+", " ", str(value)).strip()


def text_value(value):
    if isinstance(value, str):
        return clean(value)
    if isinstance(value, (int, float)):
        return str(value)
    if isinstance(value, list):
        return clean(" ".join(filter(None, [text_value(x) for x in value])))
    if isinstance(value, dict):
        for key in ("name", "description", "text", "value"):
            result = text_value(value.get(key))
            if result:
                return result
    return ""


def add_unique(items, value):
    value = clean(value)
    if value and value.lower() not in [x.lower() for x in items]:
        items.append(value)


def is_public_url(url):
    try:
        parsed = urlparse(url)

        if parsed.scheme not in ("http", "https") or not parsed.hostname:
            return False

        host = parsed.hostname.lower()

        if host == "localhost" or host.endswith(".localhost"):
            return False

        if host.endswith(".local"):
            return False

        addresses = socket.getaddrinfo(host, None)

        if not addresses:
            return False

        for result in addresses:
            address = ipaddress.ip_address(result[4][0])
            if not address.is_global:
                return False

        return True

    except Exception:
        return False


def fetch_page(url):
    current_url = url

    try:
        for _ in range(MAX_REDIRECTS + 1):
            if not is_public_url(current_url):
                return None, "URL is not a permitted public address."

            response = requests.get(
                current_url,
                headers=HEADERS,
                timeout=TIMEOUT,
                allow_redirects=False,
                stream=True
            )

            if response.is_redirect or response.is_permanent_redirect:
                location = response.headers.get("Location")
                response.close()

                if not location:
                    return None, "Redirect location missing."

                current_url = urljoin(current_url, location)
                continue

            if response.status_code >= 400:
                status = response.status_code
                response.close()
                return None, f"Website returned HTTP {status}."

            content_type = response.headers.get("Content-Type", "").lower()

            if (
                "text/html" not in content_type
                and "application/xhtml+xml" not in content_type
            ):
                response.close()
                return None, "URL did not return an HTML webpage."

            content_length = response.headers.get("Content-Length")

            if content_length:
                try:
                    if int(content_length) > MAX_PAGE_SIZE:
                        response.close()
                        return None, "Webpage is too large."
                except ValueError:
                    pass

            chunks = []
            size = 0

            for chunk in response.iter_content(chunk_size=16384):
                if not chunk:
                    continue

                size += len(chunk)

                if size > MAX_PAGE_SIZE:
                    response.close()
                    return None, "Webpage exceeded the size limit."

                chunks.append(chunk)

            encoding = response.encoding or "utf-8"
            html = b"".join(chunks).decode(encoding, errors="replace")
            final_url = response.url
            response.close()

            return {"url": final_url, "html": html}, None

        return None, "Too many redirects."

    except requests.exceptions.RequestException as error:
        return None, str(error)
    except Exception as error:
        return None, str(error)


def collect_jsonld(soup):
    objects = []

    def walk(data):
        if isinstance(data, dict):
            objects.append(data)
            for value in data.values():
                if isinstance(value, (dict, list)):
                    walk(value)

        elif isinstance(data, list):
            for item in data:
                walk(item)

    for script in soup.find_all(
        "script",
        attrs={"type": "application/ld+json"}
    ):
        try:
            walk(json.loads(script.string or script.get_text()))
        except (json.JSONDecodeError, TypeError):
            continue

    return objects


def get_meta(soup, *selectors):
    for selector in selectors:
        tag = soup.select_one(selector)

        if tag:
            value = clean(tag.get("content"))
            if value:
                return value

    return ""


def find_value(obj, keys):
    if not isinstance(obj, dict):
        return ""

    for key in keys:
        value = text_value(obj.get(key))
        if value:
            return value

    return ""


def company_from_domain(url):
    host = (urlparse(url).hostname or "").lower()

    for domain, company in KNOWN_COMPANIES.items():
        if host == domain or host.endswith("." + domain):
            return company

    return ""


def useful_role(value):
    value = clean(value)

    if not value or len(value) < 5:
        return False

    generic = {
        "job details", "careers", "career opportunities",
        "jobs", "open positions", "job openings",
        "internships", "home", "search jobs",
        "job search", "career search"
    }

    return value.lower().strip(" -|") not in generic


def role_from_title(title):
    title = clean(title)

    if not title:
        return ""

    title = re.split(
        r"\s(?:[-|–—])\s(?:Google Careers|Careers|Jobs|LinkedIn|Indeed).*",
        title,
        maxsplit=1,
        flags=re.I
    )[0].strip()

    return title if useful_role(title) else ""


def remove_ui_noise(value):
    value = clean(value)

    patterns = [
        r"\bshare\s+share\b",
        r"\bcopy link\b",
        r"\bemail this job\b",
        r"\bskip to main content\b",
        r"\bmenu\s+close\b",
        r"\bprivacy policy\b.*$",
        r"\bterms of service\b.*$",
        r"\bequal opportunity employer\b.*$",
        r"\ball rights reserved\b.*$",
        r"\bcookie settings\b.*$",
    ]

    for pattern in patterns:
        value = re.sub(pattern, " ", value, flags=re.I)

    return clean(value)


def remove_duplicate_title(description, role):
    description = clean(description)
    role = clean(role)

    if role and description.lower().startswith(role.lower()):
        description = description[len(role):].lstrip(" :-|.")

    return clean(description)


def extract_location(objects, page_text):
    for obj in objects:
        job_location = obj.get("jobLocation")
        locations = (
            job_location if isinstance(job_location, list)
            else [job_location]
        )

        for item in locations:
            if not isinstance(item, dict):
                continue

            address = item.get("address", {})

            if isinstance(address, dict):
                parts = [
                    address.get("streetAddress"),
                    address.get("addressLocality"),
                    address.get("addressRegion"),
                    address.get("addressCountry")
                ]

                location = ", ".join(
                    clean(part) for part in parts if clean(part)
                )

                if location:
                    return location

    known_places = [
        r"Bengaluru,\s*Karnataka,\s*India",
        r"Bangalore,\s*Karnataka,\s*India",
        r"Hyderabad,\s*Telangana,\s*India",
        r"Pune,\s*Maharashtra,\s*India",
        r"Mumbai,\s*Maharashtra,\s*India",
        r"Chennai,\s*Tamil Nadu,\s*India",
        r"Delhi,\s*India",
        r"Noida,\s*Uttar Pradesh,\s*India",
        r"Gurugram,\s*Haryana,\s*India"
    ]

    for pattern in known_places:
        match = re.search(pattern, page_text, re.I)
        if match:
            return clean(match.group(0))

    match = re.search(
        r"\b(?:location|based in|work location)\s*[:\-]\s*"
        r"([A-Za-z0-9 ,.-]{3,70})",
        page_text,
        re.I
    )

    if match:
        value = re.split(
            r"\b(?:bar|chart|apply|intern|apprentice)\b",
            match.group(1),
            flags=re.I
        )[0]
        return clean(value)

    return ""


def extract_skills(page_text):
    found = []
    text = page_text.lower()

    # Remove C/C++ and C++ overlap before checking individual skills.
    for skill in SKILL_NAMES:
        if skill in ("C", "C++"):
            continue

        pattern = r"(?<![A-Za-z0-9])" + re.escape(skill) + r"(?![A-Za-z0-9])"

        if re.search(pattern, page_text, re.I):
            add_unique(found, skill)

    if re.search(r"(?<![A-Za-z0-9])C\+\+(?![A-Za-z0-9])", page_text, re.I):
        add_unique(found, "C++")

    if re.search(r"(?<![A-Za-z0-9])C#(?![A-Za-z0-9])", page_text, re.I):
        add_unique(found, "C#")

    if re.search(r"\bC/C\+\+\b", page_text, re.I):
        add_unique(found, "C/C++")

    # C alone is too common. Require explicit programming-language context.
    if re.search(
        r"\b(?:programming language|coding language|proficiency in)"
        r"\s*[:\-]?\s*C(?:\s|,|\.|$)",
        page_text,
        re.I
    ):
        add_unique(found, "C")

    return found


def extract_application_url(soup, base_url):
    candidates = []

    for anchor in soup.find_all("a", href=True):
        label = clean(anchor.get_text(" ", strip=True)).lower()
        aria = clean(anchor.get("aria-label")).lower()
        title = clean(anchor.get("title")).lower()
        combined = " ".join([label, aria, title])

        if any(word in combined for word in (
            "apply", "apply now", "apply for this job",
            "application form", "register now"
        )):
            candidate = urljoin(base_url, anchor["href"])

            if urlparse(candidate).scheme in ("http", "https"):
                candidates.append(candidate)

    return candidates[0] if candidates else ""


def extract_page(url):
    fetched, error = fetch_page(url)

    if not fetched:
        return None, error

    soup = BeautifulSoup(fetched["html"], "html.parser")
    objects = collect_jsonld(soup)

    content_soup = BeautifulSoup(fetched["html"], "html.parser")

    for tag in content_soup([
        "script", "style", "noscript", "svg",
        "footer", "nav", "form"
    ]):
        tag.decompose()

    for selector in (
        "header", ".cookie-banner", ".cookie-notice",
        ".social-share", ".share-buttons",
        ".privacy-policy", ".site-footer"
    ):
        for tag in content_soup.select(selector):
            tag.decompose()

    page_text = remove_ui_noise(
        content_soup.get_text(" ", strip=True)
    )

    title = clean(soup.title.get_text()) if soup.title else ""

    # Company
    company = get_meta(
        soup,
        'meta[property="og:site_name"]',
        'meta[name="application-name"]'
    )

    for obj in objects:
        hiring = obj.get("hiringOrganization")

        if isinstance(hiring, dict):
            company = find_value(hiring, ["name"]) or company
        elif isinstance(hiring, str):
            company = clean(hiring) or company

    company = company or company_from_domain(fetched["url"])

    # Role: JSON-LD first, then meaningful page title, then H1.
    role = ""

    for obj in objects:
        job_type = obj.get("@type", [])
        if isinstance(job_type, str):
            job_type = [job_type]

        if any("JobPosting" in str(item) for item in job_type):
            candidate = find_value(obj, ["title", "name"])
            if useful_role(candidate):
                role = candidate
                break

    if not role:
        role = role_from_title(title)

    if not role:
        heading = soup.find("h1")
        candidate = clean(heading.get_text(" ", strip=True)) if heading else ""

        if useful_role(candidate):
            role = candidate

    # Description
    descriptions = []

    for value in (
        get_meta(soup, 'meta[name="description"]'),
        get_meta(soup, 'meta[property="og:description"]'),
        get_meta(soup, 'meta[name="twitter:description"]')
    ):
        value = remove_ui_noise(value)
        if len(value) > 40:
            add_unique(descriptions, value)

    for obj in objects:
        value = remove_ui_noise(find_value(obj, ["description"]))
        if len(value) > 40:
            add_unique(descriptions, value)

    for selector in (
        ".job-description", ".internship-description",
        "article", "main", '[role="main"]'
    ):
        section = content_soup.select_one(selector)

        if section:
            value = remove_ui_noise(
                section.get_text(" ", strip=True)
            )
            if len(value) > 80:
                add_unique(descriptions, value)

    description = max(descriptions, key=len) if descriptions else page_text
    description = remove_ui_noise(description)
    description = remove_duplicate_title(description, role)

    if len(description) > 3000:
        description = description[:2997].rsplit(" ", 1)[0] + "..."

    # Table rows
    rows = []

    for row in content_soup.find_all("tr"):
        cells = [
            clean(cell.get_text(" ", strip=True))
            for cell in row.find_all(["th", "td"])
        ]
        cells = [cell for cell in cells if cell]

        if cells:
            rows.append(" | ".join(cells))

    # Stipend
    stipend = ""

    money_pattern = re.compile(
        r"(?:₹|INR\b|Rs\.?\s*)\s*[\d,]+(?:\.\d+)?"
        r"(?:\s*(?:-|to)\s*(?:₹|INR\b|Rs\.?\s*)?[\d,]+(?:\.\d+)?)?"
        r"(?:\s*(?:per|/)\s*(?:month|week|year|hour))?",
        re.I
    )

    for obj in objects:
        salary = obj.get("baseSalary")

        if isinstance(salary, dict):
            value = salary.get("value", {})

            if isinstance(value, dict) and value.get("value") is not None:
                amount = value.get("value")
                currency = value.get("currency", "")

                if re.search(r"\d", str(amount)):
                    stipend = clean(f"{currency} {amount}")
                    break

    if not stipend:
        for text in rows + [page_text]:
            if re.search(
                r"stipend|salary|compensation|remuneration|pay range",
                text,
                re.I
            ):
                match = money_pattern.search(text)
                if match:
                    stipend = clean(match.group())
                    break

    # Duration
    duration = ""

    duration_pattern = re.compile(
        r"\b\d+\s*(?:-|–|to)\s*\d+\s*(?:weeks?|months?|years?)\b"
        r"|\b\d+(?:\.\d+)?\s*(?:weeks?|months?|years?)\b"
        r"|\b(?:three|four|five|six|eight|ten|twelve)\s+"
        r"(?:weeks?|months?)\b",
        re.I
    )

    for obj in objects:
        duration = find_value(obj, ["duration", "jobDuration"])
        if duration:
            break

    if not duration:
        match = duration_pattern.search(page_text)
        if match:
            duration = clean(match.group())

    # Location and work mode
    location = extract_location(objects, page_text)
    work_mode = ""

    mode_match = re.search(
        r"\b(remote|hybrid|on[- ]site|in[- ]office)\b",
        page_text,
        re.I
    )

    if mode_match:
        work_mode = clean(mode_match.group())

    if not location and work_mode.lower() == "remote":
        location = "Remote"

    # Extract labeled sections
    def labeled_section(labels, limit=1500):
        label_pattern = "|".join(re.escape(x) for x in labels)

        stop_words = (
            r"eligibility|requirements|responsibilities|qualifications|"
            r"how to apply|application process|benefits|stipend|duration|"
            r"selection process|preferred qualifications|equal opportunity|"
            r"privacy policy|terms of service|about us"
        )

        pattern = (
            r"(?:"
            + label_pattern
            + r")\s*[:\-]?\s*(.{20,"
            + str(limit)
            + r"}?)(?=\b(?:"
            + stop_words
            + r")\b|$)"
        )

        match = re.search(pattern, page_text, re.I)
        return clean(match.group(1)) if match else ""

    eligibility = ""
    experience = ""

    for obj in objects:
        eligibility = eligibility or find_value(
            obj,
            [
                "qualifications",
                "educationRequirements",
                "educationalRequirements"
            ]
        )

        experience = experience or find_value(
            obj, ["experienceRequirements"]
        )

    eligibility = eligibility or labeled_section([
        "minimum qualifications", "eligibility",
        "who can apply", "qualifications", "requirements"
    ])

    preferred_qualifications = labeled_section([
        "preferred qualifications"
    ])

    responsibilities_text = labeled_section([
        "responsibilities", "what you will do",
        "your role", "job duties"
    ])

    responsibilities_text = re.sub(
        r"(?:privacy policy|equal opportunity employer|"
        r"terms of service|all rights reserved).*",
        "",
        responsibilities_text,
        flags=re.I
    )

    responsibilities = [
        clean(item)
        for item in re.split(r"[;•\n]+", responsibilities_text)
        if len(clean(item)) > 15
    ][:8]

    skills = extract_skills(page_text)

    # Application URL
    application_url = extract_application_url(
        content_soup, fetched["url"]
    )

    # Deadline
    deadline = ""

    deadline_match = re.search(
        r"(?:last date|deadline|apply before|closing date)"
        r"\s*[:\-]?\s*([A-Za-z0-9 ,./-]{5,40})",
        page_text,
        re.I
    )

    if deadline_match:
        deadline = clean(deadline_match.group(1))

    application_process = labeled_section([
        "how to apply", "application process", "application procedure"
    ])

    selection_process = labeled_section([
        "selection process", "selection procedure", "interview process"
    ])

    openings_match = re.search(
        r"\b\d+\s+(?:openings|positions|vacancies|interns)\b",
        page_text,
        re.I
    )

    openings = clean(openings_match.group()) if openings_match else ""

    emails = list(dict.fromkeys(re.findall(
        r"\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b",
        page_text
    )))

    phones = list(dict.fromkeys(re.findall(
        r"(?<!\w)(?:\+?\d[\d\s().-]{7,}\d)(?!\w)",
        page_text
    )))

    # Relevant links on the same hostname only
    links = []
    base_host = (urlparse(fetched["url"]).hostname or "").lower()

    for anchor in content_soup.find_all("a", href=True):
        anchor_text = clean(
            anchor.get_text(" ", strip=True)
        ).lower()

        href = urldefrag(
            urljoin(fetched["url"], anchor["href"])
        )[0]

        parsed_link = urlparse(href)

        if (
            any(word in anchor_text for word in RELEVANT_LINK_WORDS)
            and parsed_link.hostname
            and parsed_link.hostname.lower() == base_host
            and is_public_url(href)
        ):
            add_unique(links, href)

    return {
        "url": fetched["url"],
        "title": title,
        "company_name": company,
        "internship_role": role,
        "description": description,
        "stipend": stipend,
        "duration": duration,
        "location": location,
        "work_mode": work_mode,
        "eligibility": eligibility,
        "preferred_qualifications": preferred_qualifications,
        "experience": experience,
        "skills": skills,
        "responsibilities": responsibilities,
        "application_deadline": deadline,
        "application_url": application_url,
        "application_process": application_process,
        "selection_process": selection_process,
        "openings": openings,
        "contact_emails": emails,
        "contact_numbers": phones,
        "links": links,
        "page_text": page_text
    }, None


def extract_page_information(url):
    try:
        parsed = urlparse(url)

        if parsed.scheme not in ("http", "https") or not parsed.hostname:
            return {
                "success": False,
                "message": "Invalid URL"
            }

        first_page, error = extract_page(url)

        if not first_page:
            return {
                "success": False,
                "message": f"Could not extract webpage: {error}"
            }

        pages = [first_page]
        visited = {first_page["url"].lower()}

        candidates = first_page["links"][:MAX_PAGES * 2]

        for link in candidates:
            if len(pages) >= MAX_PAGES:
                break

            normalized = link.lower()

            if normalized in visited:
                continue

            visited.add(normalized)

            page, _ = extract_page(link)

            if page:
                pages.append(page)

        fields = [
            "company_name", "internship_role", "description",
            "stipend", "duration", "location", "work_mode",
            "eligibility", "preferred_qualifications", "experience",
            "application_deadline", "application_url",
            "application_process", "selection_process", "openings"
        ]

        merged = {}

        for field in fields:
            merged[field] = ""

            for page in pages:
                value = page.get(field)

                if value:
                    merged[field] = value
                    break

        list_fields = [
            "skills", "responsibilities",
            "contact_emails", "contact_numbers"
        ]

        for field in list_fields:
            combined = []

            for page in pages:
                for value in page.get(field, []):
                    add_unique(combined, value)

            merged[field] = combined

        recruiter_name = ""
        recruiter_email = ""

        merged["recruiter_name"] = recruiter_name
        merged["recruiter_email"] = recruiter_email

        display_fields = {}
        field_status = {}

        for key, value in merged.items():
            if isinstance(value, list):
                display_value = ", ".join(value)
            else:
                display_value = clean(value)

            if display_value:
                display_fields[key] = display_value
                field_status[key] = "Extracted"
            else:
                display_fields[key] = NOT_MENTIONED
                field_status[key] = "Not mentioned"

        return {
            "success": True,

            # Existing Android/API fields
            "company_name": merged["company_name"],
            "internship_role": merged["internship_role"],
            "description": merged["description"],
            "stipend": merged["stipend"],
            "duration": merged["duration"],
            "location": merged["location"],
            "recruiter_name": recruiter_name,
            "recruiter_email": recruiter_email,

            # Additional extracted information
            "work_mode": merged["work_mode"],
            "eligibility": merged["eligibility"],
            "preferred_qualifications": merged["preferred_qualifications"],
            "experience": merged["experience"],
            "skills": merged["skills"],
            "responsibilities": merged["responsibilities"],
            "application_deadline": merged["application_deadline"],
            "application_url": merged["application_url"],
            "application_process": merged["application_process"],
            "selection_process": merged["selection_process"],
            "openings": merged["openings"],
            "contact_emails": merged["contact_emails"],
            "contact_numbers": merged["contact_numbers"],

            # Extraction transparency
            "field_status": field_status,
            "display_fields": display_fields,
            "page_title": first_page["title"],
            "source_url": first_page["url"],
            "pages_checked": [page["url"] for page in pages],
            "message": (
                f"Extraction completed. Checked {len(pages)} webpage(s). "
                "Some websites may restrict automated access."
            )
        }

    except Exception as error:
        return {
            "success": False,
            "message": f"Extraction failed: {error}"
        }
