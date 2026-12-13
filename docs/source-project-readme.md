> Kaynak ASP.NET Core projesinin README belgesi, modernizasyon öncesi haliyle korunmuştur. Buradaki eğitim/kurum/proje iddiaları kaynak projeye aittir. Güncel Java dönüşümü için [ana README](../README.md).

# 📚 Library Management System
<img width="1920" height="1027" alt="LB_Home" src="https://github.com/user-attachments/assets/02005af7-5098-4c6b-a339-08fac64ba48c" />

A comprehensive library management system built with **ASP.NET Core MVC**, implementing **Layered Architecture** principles and modern web development practices.

## 🎓 Project Context

This project was developed as the **capstone project** for the **MSCD Software Specialist Training Program** at **Arı Bilgi Bilişim Teknolojileri**, demonstrating proficiency in full-stack .NET development and architectural design patterns.

## ✨ Key Features

### 📖 Book Management
- **Add New Books** with detailed information (Title, Publish Year, Description, Cover Image)
- **Dynamic Category & Author Creation** during book creation process
- **Comprehensive Book Listing** with search and filter capabilities
- **Book Details View** with complete information display
- **Edit & Delete Operations** with data integrity checks

### 👥 Author Management
- **Author Profiles** with full name and book count tracking
- **Author Details Page** showing all books by the author
- **CRUD Operations** (Create, Read, Update, Delete)
- **Dynamic Author Creation** from book creation form

### 📂 Category Management
- **Category Organization** with book count tracking
- **Creation Date Tracking** for administrative purposes
- **Category Details** showing all books in category
- **Full CRUD Operations**

### 🔍 Advanced Search & Filtering
- **Multi-criteria Search** (by Book Title, Author Name, Category)
- **Real-time Filtering** with dynamic results
- **User-friendly Search Interface**

### 🖼️ File Management
- **Image Upload System** for book covers
- **File Validation** (format, size restrictions)
- **Organized File Storage** in dedicated folders

## 🏗️ Architecture & Technologies
The main structure I created:
<img width="607" height="328" alt="detailed_layeredarch" src="https://github.com/user-attachments/assets/cab7e8ba-96da-4879-ba37-2f2d7277578d" />


### **Technology Stack**
- **Framework**: ASP.NET Core MVC 8+
- **Database**: Microsoft SQL Server
- **ORM**: Entity Framework Core
- **Frontend**: HTML5, CSS3, Bootstrap 5
- **JavaScript**: jQuery
- **Icons**: Font Awesome
- **Object Mapping**: AutoMapper

### **Architectural Pattern: Layered Architecture**

```
📁 Solution Structure
├── 🎨 Presentation Layer (UI.Web)
│   ├── Controllers/
│   ├── Views/
│   ├── Models/ (ViewModels)
│   ├── Helpers/ (FileUploadService)
│   └── wwwroot/ (Static files, uploads)
│
├── 💼 Business Layer
│   ├── Services/ (Business Logic)
│   └── Middlewares/
│
├── 🎯 Core Layer
│   ├── Abstracts/ (Interfaces)
│   │   ├── IRepositories/
│   │   ├── IServices/
│   │   └── IUnitOfWork
│   └── Concretes/
│       ├── DTOs/ (Data Transfer Objects)
│       ├── Entities/ (Domain Models)
│       └── Maps/ (AutoMapper Profiles)
│
├── 🗄️ Data Access Layer
│   ├── Contexts/ (DbContext)
│   ├── Repositories/ (Data Access)
│   ├── Migrations/
│   └── UnitOfWork/
│
└── 🛠️ Utilities
    ├── Generics/ (Generic Repository Pattern)
    └── Results/ (Result Patterns)
```

## 🗃️ Database Schema

### **Core Entities**
- **Books**
<img width="1920" height="1033" alt="LB_dbo books" src="https://github.com/user-attachments/assets/9c642945-704c-4450-a55d-a55cbfde538a" />

- **Authors**
<img width="1920" height="1028" alt="LB_dbo authors" src="https://github.com/user-attachments/assets/17e22773-6a53-4290-ba48-5ce8bfde9408" />

- **Categories**
<img width="1920" height="1027" alt="LB_dto categories" src="https://github.com/user-attachments/assets/3a47b8ee-e54a-42f5-985c-6650f6c9035a" />


### **Relationships**
- Book ➤ Author (Many-to-One)
- Book ➤ Category (Many-to-One)

## 🚀 Getting Started

### **Prerequisites**
- .NET 8.0 SDK or later
- SQL Server (LocalDB or Full Version)
- Visual Studio 2022 or VS Code

### **Installation Steps**

1. **Clone the Repository**
   ```bash
   git clone [repository-url]
   cd LibraryManagement
   ```

2. **Restore NuGet Packages**
   ```bash
   dotnet restore
   ```

3. **Update Connection String**
   ```json
   // appsettings.json
   {
     "ConnectionStrings": {
       "DefaultConnection": "Server=(localdb)\\mssqllocaldb;Database=LibraryDB;Trusted_Connection=true"
     }
   }
   ```

4. **Apply Migrations**
   ```bash
   dotnet ef database update
   ```

5. **Run the Application**
   ```bash
   dotnet run
   ```

## 📱 Application Screenshots
### 🏠 Home Page
- Clean, intuitive interface showing book collection
- Advanced search functionality
- Easy navigation to all features
  <img width="1917" height="1027" alt="LB_Home_Filter" src="https://github.com/user-attachments/assets/b0dae529-69fa-40d1-aeb9-43ade566161e" />


### 📚 Book Management
- **Add New Book**: Comprehensive form with image upload
- **Book Listing**: Organized grid view with pagination
- **Book Details**: Full information display with cover image
  <img width="1920" height="1023" alt="LB_AddBook" src="https://github.com/user-attachments/assets/8e4cdc54-b620-4a04-9f0a-36f286adf7a1" />
  <img width="1920" height="1032" alt="LB_AddBook_author" src="https://github.com/user-attachments/assets/daef2ed4-89be-4941-b4ee-cbd5c85b8e81" />
  <img width="1920" height="1012" alt="LB_AddBook_categoryorauthor" src="https://github.com/user-attachments/assets/97f1e799-8f6b-4ad6-9f29-fbab278254bd" />


### 👤 Author Management
- **Author Profiles**: Complete author information
- **Book Count Tracking**: Shows productivity metrics
- **Author Details**: Lists all books by author
  <img width="1920" height="1027" alt="LB_Authors" src="https://github.com/user-attachments/assets/90375703-b600-43c8-b73b-fb9bf5c03ea0" />
  <img width="1917" height="1031" alt="LB_Author_Details" src="https://github.com/user-attachments/assets/77cd66c4-f728-4cfc-96ed-7e122a6ef3fe" />
  <img width="1877" height="1022" alt="LB_Author_Edit" src="https://github.com/user-attachments/assets/d0bd0b00-7920-49b8-91e0-99d235e3c217" />
  <img width="1913" height="1017" alt="LB_Authors_Delete" src="https://github.com/user-attachments/assets/6f26daf1-f971-44c1-be3e-12e5eb3e68a8" />
  <img width="1917" height="1002" alt="LB_Books_CreateJFIFfileuploaderror" src="https://github.com/user-attachments/assets/48a00bd7-05b8-4055-b860-66646f144c8d" />


### 🏷️ Category Management
- **Category Overview**: Shows organization structure
- **Book Distribution**: Visual representation of collection
- **Category Details**: Filtered book listings
  <img width="1920" height="1022" alt="LB_Categories" src="https://github.com/user-attachments/assets/b6f542fe-7bc1-4fca-9caa-2d9dbcf9a407" />
  <img width="1918" height="1021" alt="LB_Categories_Details" src="https://github.com/user-attachments/assets/544f38be-b754-4581-9905-4b48d12a57ff" />
  <img width="1920" height="1021" alt="LB_Categories_Edit" src="https://github.com/user-attachments/assets/e29cd3f9-6ca9-4803-b557-2907877facb0" />
  <img width="1910" height="1020" alt="LM_Categories_Create" src="https://github.com/user-attachments/assets/16b08003-0431-45e7-8499-b1bc4511c1be" />
  <img width="1920" height="1021" alt="LB_Categories_Delete" src="https://github.com/user-attachments/assets/ab29e7a6-d154-46f4-b950-19f4c16a2831" />

## 🔧 Design Patterns & Best Practices

### **Implemented Patterns**
- ✅ **Repository Pattern**: Clean data access abstraction
- ✅ **Unit of Work Pattern**: Transaction management
- ✅ **Dependency Injection**: Loose coupling and testability
- ✅ **DTO Pattern**: Data transfer optimization
- ✅ **Result Pattern**: Consistent error handling
- ✅ **MVC Pattern**: Clear separation of concerns

### **Code Quality Features**
- ✅ **SOLID Principles** adherence
- ✅ **Clean Code** practices
- ✅ **Error Handling** with user-friendly messages
- ✅ **Validation** on both client and server sides
- ✅ **Responsive Design** for mobile compatibility

## 🎯 Learning Outcomes

This project demonstrates proficiency in:

- **Full-Stack Development** with .NET Core ecosystem
- **Database Design** and Entity Framework Core
- **Layered Architecture** implementation
- **Modern Web UI/UX** with Bootstrap and responsive design
- **File Upload & Management** systems
- **Search & Filter** functionality implementation
- **CRUD Operations** with proper validation
- **Error Handling** and user experience optimization


## 👨‍💻 Developer

**Seyma Nur Dalamanli**
- 🎓 MSCD Software Specialist - Arı Bilgi Bilişim Teknolojileri
- 💼 LinkedIn: (https://www.linkedin.com/in/seyma-nur-dalamanli/)

---

*This project represents the culmination of 4 months of intensive software development training, showcasing modern .NET development practices and architectural design principles.*
