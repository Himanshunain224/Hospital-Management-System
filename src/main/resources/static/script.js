const API_URL = "/api/patients";
const byId = id => document.getElementById(id);
const patientForm = byId("patientForm");
const patientTable = byId("patientTable");
const messageBox = byId("message");
const search = byId("searchInput");
let patients = [];
let messageTimer;
let loadVersion = 0;
let editVersion = 0;
let saving = false;

function showMessage(message, type) {
    clearTimeout(messageTimer);
    messageBox.textContent = message;
    messageBox.className = "message " + type;
    messageTimer = setTimeout(() => {
        messageBox.className = "message";
        messageBox.textContent = "";
    }, 5000);
}

async function request(url, method = "GET", data) {
    const headers = {Accept: "application/json"};
    if (method !== "GET") {
        const csrf = await request("/api/csrf");
        headers[csrf.headerName] = csrf.token;
    }
    if (data) headers["Content-Type"] = "application/json";
    const response = await fetch(url, {method, headers, body: JSON.stringify(data)});
    if (response.status === 401 || response.status === 403) {
        window.location.replace("/login");
        throw new Error("Please sign in again.");
    }
    if (!response.ok) {
        const error = await response.json().catch(() => null);
        throw new Error(error?.detail || "Request failed. Please try again.");
    }
    if (response.status !== 204) return response.json();
}

async function loadPatients() {
    const version = ++loadVersion;
    try {
        const records = await request(API_URL);
        if (version !== loadVersion) return;
        patients = records;
        search.disabled = false;
        byId("status").classList.remove("offline");
        byId("statusText").textContent = "System Online";
        filterPatients();
        updateStatistics();
    } catch (error) {
        if (version !== loadVersion) return;
        patients = [];
        search.disabled = true;
        byId("status").classList.add("offline");
        byId("statusText").textContent = "Load failed";
        byId("recordCount").textContent = "Records unavailable";
        for (const count of document.querySelectorAll(".stat-card h2")) count.textContent = "—";
        emptyRow("Unable to load patients. Select Refresh to try again.");
    }
}

function filterPatients() {
    const term = search.value.trim().toLowerCase();
    const matches = patients.filter(p =>
        [p.name, p.email, p.phone, p.id].some(value => String(value).toLowerCase().includes(term))
    );
    displayPatients(matches);
}

function emptyRow(message) {
    patientTable.replaceChildren();
    const cell = patientTable.insertRow().insertCell();
    cell.colSpan = 7;
    cell.className = "empty-state";
    cell.textContent = message;
}

function displayPatients(data) {
    patientTable.replaceChildren();
    byId("recordCount").textContent = "Showing " + data.length + " of " + patients.length + " patients";
    if (!data.length) return emptyRow("No patients found.");

    for (const patient of data) {
        const row = patientTable.insertRow();
        for (const key of ["id", "name", "email", "phone", "age"]) {
            const cell = row.insertCell();
            cell.textContent = patient[key];
            if (key === "name") cell.className = "patient-name";
        }
        const gender = document.createElement("span");
        const label = patient.gender?.toLowerCase();
        gender.className = "gender-badge gender-" + (["male", "female"].includes(label) ? label : "other");
        gender.textContent = patient.gender;
        row.insertCell().append(gender);

        const actions = document.createElement("div");
        actions.className = "action-buttons";
        for (const [title, style, handler] of [
            ["Edit", "edit", editPatient],
            ["Quick Edit", "patch", quickUpdatePatient],
            ["Delete", "delete", deletePatient]
        ]) {
            const button = document.createElement("button");
            button.className = "action-btn " + style + "-btn";
            button.textContent = title;
            button.addEventListener("click", () => handler(patient));
            actions.append(button);
        }
        row.insertCell().append(actions);
    }
}

function updateStatistics() {
    const male = patients.filter(p => p.gender?.toLowerCase() === "male").length;
    const female = patients.filter(p => p.gender?.toLowerCase() === "female").length;
    byId("totalPatients").textContent = patients.length;
    byId("malePatients").textContent = male;
    byId("femalePatients").textContent = female;
    byId("otherPatients").textContent = patients.length - male - female;
}

async function save(url, method, data, message, onSuccess) {
    if (saving) return;
    saving = true;
    ++editVersion;
    byId("submitBtn").disabled = true;
    try {
        await request(url, method, data);
        onSuccess();
        showMessage(message, "success");
        await loadPatients();
    } catch (error) {
        showMessage(error.message, "error");
    } finally {
        saving = false;
        byId("submitBtn").disabled = false;
    }
}

patientForm.addEventListener("submit", event => {
    event.preventDefault();
    const id = byId("patientId").value;
    const patient = {
        name: byId("name").value.trim(),
        email: byId("email").value.trim(),
        phone: byId("phone").value.trim(),
        age: Number(byId("age").value),
        gender: byId("gender").value
    };
    const version = editVersion + 1;
    save(API_URL + (id ? "/" + id : "/register"), id ? "PUT" : "POST", patient,
        id ? "Patient updated." : "Patient registered.", () => {
            if (version === editVersion) resetForm();
        });
});

async function editPatient({id}) {
    if (saving) return;
    const version = ++editVersion;
    try {
        const patient = await request(API_URL + "/" + id);
        if (version !== editVersion) return;
        byId("patientId").value = id;
        for (const key of ["name", "email", "phone", "age", "gender"]) {
            byId(key).value = patient[key];
        }
        byId("formTitle").textContent = "Update Patient Details";
        byId("formBadge").textContent = "EDIT PATIENT";
        byId("submitBtn").textContent = "Update Patient";
        byId("cancelBtn").classList.remove("hidden");
        byId("register").scrollIntoView({behavior: "smooth"});
    } catch (error) {
        if (version === editVersion) showMessage(error.message, "error");
    }
}

function quickUpdatePatient({id, name}) {
    if (saving) return;
    const value = prompt("Enter updated patient name:", name)?.trim();
    if (value === undefined) return;
    if (!value) return showMessage("Patient name cannot be empty.", "error");
    save(API_URL + "/" + id, "PATCH", {name: value}, "Patient name updated.", () => {
        if (byId("patientId").value === String(id)) byId("name").value = value;
    });
}

function deletePatient({id, name}) {
    if (saving || !confirm("Delete patient " + name + " (ID " + id + ")?")) return;
    save(API_URL + "/" + id, "DELETE", undefined, "Patient deleted.", () => {
        if (byId("patientId").value === String(id)) resetForm();
    });
}

function resetForm() {
    ++editVersion;
    patientForm.reset();
    byId("patientId").value = "";
    byId("formTitle").textContent = "Register New Patient";
    byId("formBadge").textContent = "NEW PATIENT";
    byId("submitBtn").textContent = "Register Patient";
    byId("cancelBtn").classList.add("hidden");
}

function setMenu(open) {
    byId("sidebar").classList.toggle("open", open);
    byId("menuToggle").setAttribute("aria-expanded", String(open));
}

byId("menuToggle").addEventListener("click", () => setMenu(true));
byId("backdrop").addEventListener("click", () => setMenu(false));
document.addEventListener("keydown", event => {
    if (event.key === "Escape") setMenu(false);
});
const links = document.querySelectorAll(".nav-link");
for (const link of links) {
    link.addEventListener("click", () => {
        if (link.hash === "#register") resetForm();
        for (const item of links) item.classList.toggle("active", item === link);
        setMenu(false);
    });
}
byId("addPatient").addEventListener("click", () => document.querySelector('a[href="#register"]').click());
byId("cancelBtn").addEventListener("click", resetForm);
byId("refresh").addEventListener("click", loadPatients);
search.addEventListener("input", filterPatients);
loadPatients();
