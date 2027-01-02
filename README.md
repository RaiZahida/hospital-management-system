# Hospital Management System

A Java project for booking doctor appointments and managing patient bills. Patients use a website with a chat assistant, and staff use a separate page for visits and payments.

Semester project for Object Oriented Analysis and Design, Group 9, Department of Software Engineering, GCUF.

![Home page](docs/home.png)

## Use cases

| ID | Use case | Folder |
|---|---|---|
| UC-01 | Register Patient | `Register patient` |
| UC-02 | Book Appointment | `appointments` |
| UC-03 | Dispense Medicine | `pharmacy` |
| UC-04 | Generate Bill | `billing` |

The `web` folder has the website, and the `chatbot` folder has the chat assistant.

## Run the project

You need Java 21 or newer. On Ubuntu:

```bash
sudo apt install openjdk-21-jdk-headless
```

Then download the project and start it:

```bash
git clone https://github.com/RaiZahida/hospital-management-system.git
cd hospital-management-system
bash run.sh
```

- Patient website: http://localhost:8090
- Staff page: http://localhost:8090/staff
- Pharmacy page: http://localhost:8090/pharmacy

Press `Ctrl + C` to stop.

## How a visit works

1. **Booked.** The patient chooses a doctor and a time in the chat, and sees the expected bill.
2. **Visit done.** Staff click **Visit done, make bill** after the doctor has seen the patient.
3. **Paid.** Staff click **Payment received** when the patient pays at the reception.

Patients can follow each step on the **My appointments** page.

| Booking in the chat | My appointments |
|---|---|
| ![Chat](docs/chat.png) | ![My appointments](docs/my-appointments.png) |

![Staff page](docs/staff.png)

### Billing rules

- The consultation fee is Rs 1,500 for every doctor.
- Medicines are added to the bill.
- Patients aged 60 or older get 20% off.
- A bill is made only after the visit, and only once.
- Bills are paid in full.

### Sample patients

These people are not real. Use them to sign in and try the website.

| Patient ID | Phone | Step |
|---|---|---|
| P001 | 03001234567 | Booked |
| P002 | 03007654321 | Visit done, not paid |
| P003 | 03211234567 | Paid |

## Connect the chat assistant

The website runs without this part, but the chat then cannot understand free text such as "I have a rash". The assistant uses [n8n](https://n8n.io) and Google Gemini.

1. Start n8n at http://localhost:5678.
2. Create an empty workflow and import `chatbot/n8n-workflow.json`.
3. Open the **Gemini** box and add your own Gemini API key.
4. Publish the workflow.

Keep the API key inside n8n. Do not add it to this repository.

If n8n runs at another address, set `AI_URL` when you start the project:

```bash
AI_URL=http://localhost:5678/webhook/hospital-assistant bash run.sh
```

### Safety

- Java checks for danger signs, such as chest pain, before the AI. It then tells the patient to call 1122.
- The assistant does not give medicine advice.
- The patient's registered name, phone number, Patient ID and bill are not sent to the AI. Messages typed in the chat are sent, so patients should not write private details there.

## Run the tests

Install JUnit 5 on Ubuntu:

```bash
sudo apt install junit5
```

Run these commands from the project folder:

```bash
javac -cp "/usr/share/java/*" -sourcepath "appointments:billing:pharmacy:Register patient:chatbot" -d /tmp/hms-tests appointments/*Test.java billing/*Test.java pharmacy/*Test.java chatbot/*Test.java "Register patient"/*Test.java

java -cp "/usr/share/java/*:/tmp/hms-tests" org.junit.platform.console.ConsoleLauncher --scan-classpath /tmp/hms-tests --disable-banner

java -cp /tmp/hms-tests RegisterPatientTest
```

There are 54 JUnit tests, and 2 Register Patient tests that run with the last command.

## Design patterns

| Pattern | Where | Why |
|---|---|---|
| State | `appointments` | An appointment allows different actions when it is booked, completed, cancelled or missed. |
| Observer | `pharmacy` | The pharmacist is alerted when medicine stock is low. |
| Strategy | `billing` | The discount rule can change without changing the billing code. |

## Limits

- Data is kept in memory, so new patients and bookings are lost when the app stops.
- The staff page has no login.
- This is a student project. Do not use it for real patients.
