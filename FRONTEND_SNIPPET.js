// Replace the authForm.onsubmit handler in orbital-chemistry-site.html with this.
document.getElementById("authForm").onsubmit = async function (e) {
  e.preventDefault();
  var msg = document.getElementById("amsg");
  if (mode !== "sign") { msg.textContent = "Login will be added next."; return; }
  msg.textContent = "Creating account...";
  try {
    var res = await fetch("http://localhost:8080/api/auth/signup", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        fullName: document.getElementById("an").value,
        email: document.getElementById("ae").value,
        password: document.getElementById("ap").value
      })
    });
    var data = await res.json();
    if (res.ok) {
      msg.textContent = "Account created. You can log in now.";
      this.reset(); setMode("login");
    } else {
      var detail = data.errors ? " " + Object.values(data.errors).join(". ") : "";
      msg.textContent = data.message + "." + detail;
    }
  } catch (err) {
    msg.textContent = "Cannot reach the server. Check that the backend is running.";
  }
};
