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
