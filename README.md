Acknowledgements

- [MPAndroidChart](https://github.com/PhilJay/MPAndroidChart)  - for the analytics charts - [QRServer API](https://goqr.me/api/)  - for QR code generation - [Firebase Console](https://console.firebase.google.com/) 
YT : https://youtu.be/n7grAhTSUK8?si=t1Ksic8aJzNykCiP 
GH : https://github.com/letago-ms/queue_quick.git 

Build and run 

Open the project in Android Studio and run `./gradlew assembleDebug`, then install 
on a device or emulator (API 24+). Andriod 6 + 

Overview 

QueueQuick is a queue management application designed to improve the way 
patients and staff manage waiting lines in healthcare facilities. Instead of waiting 
physically in long queues, patients can join a virtual queue, monitor their position, 
and receive notifications when their turn is approaching.  
The application provides separate functionality for patients and staff. Patients can 
manage their queue participation, while staff can manage the queue and update 
patient statuses.  

Purpose  

The purpose of QueueQuick is to reduce unnecessary physical waiting times and 
make queue management more convenient and efficient.  
The application allows patients to: 
• Join a virtual queue 
• Receive a queue number 
• Monitor their position in the queue 
• Receive notifications about their turn 
• Check in using a QR code.  
Staff members can manage queues, call the next patient, update queue status, and 
access queue-related statistics. 

Key Features 

• Patient Registration and Login- Users can create an account and securely log 
into the application. 
• Virtual Queue- Patients can join a queue without having to wait physically. 
• Queue Monitoring- Patients can view their queue number, position, number of 
people ahead, estimated waiting times, and current status. 
• QR Code Check-in- Patients can scan a QR code provided by the facility to 
check into a queue. 
• Notifications- Patients can receive updates about their queue, including when 
their turn is approaching, when they are called, and when delays occur.  
• Staff Dashboard- Staff can access statistics and reports related to queue 
activity. 
• Offline Support- Local storage can be used to cache relevant queue 
information and synchronise changes when connectivity is restored. the features are for join queue and cancel ticket. 
**KEY NOTE: Ensure that you wait at least 10 seconds as you enter queue offline to see the pop up indicating it will join once there's internet connection and likewise
when exiting the queue**

Data Management  

QueueQuick uses Firebase as part of its data management and application 
architecture. Firebase Authentication manages user authentication, while Firestore 
stores user and queue information. 
User data includes information such as the user’s name, surname, email, role, 
notification preferences, and timestamps. Queue data includes the queue number, 
user ID, department, position, number of people ahead, estimated waiting time, 
queue status, and timestamps. 
The application also supports local storage through Room/SQLite for offline 
functionality. This allows relevant information to remain available when an internet 
connection is unavailable and synchronises changes when the connection is 
restored. 

images
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 49" src="https://github.com/user-attachments/assets/a0f40207-4808-4971-8bc8-39dd76a5bf9f" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50 (1)" src="https://github.com/user-attachments/assets/0422e27a-5605-489f-939c-01facf9e4c71" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50 (2)" src="https://github.com/user-attachments/assets/5efd2291-bc1a-4e41-8922-367a5ad0e809" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50 (3)" src="https://github.com/user-attachments/assets/d89b97e0-b2c1-4ed2-a041-f44f0c6d9c43" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50 (4)" src="https://github.com/user-attachments/assets/e5888998-a61a-4852-a5d3-0c44849c77b7" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50 (5)" src="https://github.com/user-attachments/assets/c830f069-f177-4d6d-9b2f-cef39103c48c" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 50" src="https://github.com/user-attachments/assets/4c52820f-f20c-44e8-b0be-c60f7539cadb" />
<img width="738" height="1600" alt="home QQ" src="https://github.com/user-attachments/assets/d513d22c-4e8a-4624-9099-691dd13ec707" />
<img width="738" height="1600" alt="personal dt" src="https://github.com/user-attachments/assets/0d16a89b-a650-4191-892a-eb05bfd86146" />
<img width="738" height="1600" alt="Join QQ" src="https://github.com/user-attachments/assets/b05032bc-1f42-4cf0-821b-4fcd28578a99" />
<img width="738" height="1600" alt="Lan QQ" src="https://github.com/user-attachments/assets/c5aaaf43-7d3b-4b29-a826-86ff98a9869c" />
<img width="738" height="1600" alt="Language QQ" src="https://github.com/user-attachments/assets/453d2df9-6b97-4acb-870c-f59e8a2a75f8" />
<img width="738" height="1600" alt="NotificationsQQ" src="https://github.com/user-attachments/assets/62a7777d-79f6-4ac7-a586-1a73543f001a" />
<img width="738" height="1600" alt="QR Code QQ" src="https://github.com/user-attachments/assets/b50bc4ff-ef97-4833-809d-400cb77c9814" />
<img width="738" height="1600" alt="QueNot" src="https://github.com/user-attachments/assets/5d28e82d-8290-4673-aa8a-c3c92fc9ec30" />
<img width="738" height="1600" alt="QueueQQ" src="https://github.com/user-attachments/assets/475a5156-3890-4a1b-86b7-59c39ae63381" />
<img width="738" height="1600" alt="Secut" src="https://github.com/user-attachments/assets/3e4b0267-3445-42d5-8c60-ddee401fb809" />
<img width="738" height="1600" alt="WhatsApp Image 2026-11-05 at 21 39 49 (1)" src="https://github.com/user-attachments/assets/ac95eabd-c846-4f08-903f-86935013fe48" />
