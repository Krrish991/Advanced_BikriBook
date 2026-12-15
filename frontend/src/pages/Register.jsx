import { useState } from "react";

function Register() {
  const [formData, setFormData] = useState({
    name: "",
    businessName: "",
    ownerName: "",
    email: "",
    password: "",
    confirmPassword: "",
    securityQuestion: "",
    securityAnswer: "",
  });
  const [shown, setShown] = useState({});

  const [message, setMessage] = useState("");
  const [messageType, setMessageType] = useState("error");
  const [loading, setLoading] = useState(false);

  const handleChange = (e) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value,
    });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (formData.password !== formData.confirmPassword) { setMessageType("error"); setMessage("Passwords do not match"); return; }
    if (!/^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[^A-Za-z0-9\s]).{8,}$/.test(formData.password)) { setMessageType("error"); setMessage("Use at least 8 characters with uppercase, lowercase, a number, and a special character."); return; }
    setLoading(true);
    setMessage("");

    try {
      const response = await fetch("http://localhost:8081/api/auth/register", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify(formData),
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(data.message || "Registration failed");
      }

      setMessage(data.message);
      setMessageType("success");
      setFormData({ name: "", businessName: "", ownerName: "", email: "", password: "", confirmPassword: "", securityQuestion: "", securityAnswer: "" });
    } catch (error) {
      setMessageType("error");
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div style={{ maxWidth: "400px", margin: "50px auto" }}>
      <h1>BikriBook</h1>
      <h2>Sign Up</h2>

      <form onSubmit={handleSubmit}>
        <input
          type="text"
          name="name"
          placeholder="Your name"
          value={formData.name}
          onChange={handleChange}
          required
        />

        <h3>Business Details</h3>
        <input
          type="text"
          name="businessName"
          placeholder="Business Name"
          value={formData.businessName}
          onChange={handleChange}
          required
        />
        <input
          type="text"
          name="ownerName"
          placeholder="Owner Name"
          value={formData.ownerName}
          onChange={handleChange}
          required
        />

        <br />
        <br />

        <input
          type="email"
          name="email"
          placeholder="Email address"
          value={formData.email}
          onChange={handleChange}
          required
        />

        <br />
        <br />

        <input
          type={shown.password ? "text" : "password"}
          name="password"
          placeholder="Create a strong password"
          value={formData.password}
          onChange={handleChange}
          minLength={8}
          required
        />
        <button type="button" aria-label={shown.password ? "Hide password" : "Show password"} onClick={() => setShown({ ...shown, password: !shown.password })}>{shown.password ? "Hide" : "Show"}</button>

        <input type={shown.confirmPassword ? "text" : "password"} name="confirmPassword" placeholder="Confirm Password" value={formData.confirmPassword} onChange={handleChange} required />
        <button type="button" aria-label={shown.confirmPassword ? "Hide password" : "Show password"} onClick={() => setShown({ ...shown, confirmPassword: !shown.confirmPassword })}>{shown.confirmPassword ? "Hide" : "Show"}</button>
        <p>Password must have 8+ characters, uppercase, lowercase, a number, and a special character.</p>

        <select name="securityQuestion" value={formData.securityQuestion} onChange={handleChange} required>
          <option value="">Choose a security question</option>
          <option value="first_school">What was the name of your first school?</option>
          <option value="birth_city">In which city were you born?</option>
          <option value="mother_name">What is your mother's name?</option>
          <option value="first_pet">What was the name of your first pet?</option>
        </select>
        <input name="securityAnswer" placeholder="Security Answer" value={formData.securityAnswer} onChange={handleChange} required />

        <br />
        <br />

        <button type="submit" disabled={loading}>
          {loading ? "Please wait…" : "Sign Up"}
        </button>
      </form>

      {message && <p className={`notice notice--${messageType}`} role={messageType === "error" ? "alert" : "status"}>{message}</p>}
    </div>
  );
}

export default Register;
