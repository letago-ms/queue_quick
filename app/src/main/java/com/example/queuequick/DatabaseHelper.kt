package com.example.queuequick

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context):
SQLiteOpenHelper(context, "QueueQuickDB",null,1){
    override fun onCreate(db: SQLiteDatabase){
        db.execSQL(
            """
            CREATE TABLE users(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                surname TEXT NOT NULL,
                email TEXT UNIQUE NOT NULL,
                password TEXT NOT NULL,
                role TEXT NOT NULL
            )
                """.trimIndent()
        )
    }
    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ){
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }
    fun registerUser(
        name:String,
        surname:String,
        email:String,
        password:String,
        role:String,
    ):Boolean{
        val db=writableDatabase
        val values= ContentValues()

        values.put("name",name)
        values.put("surname",surname)
        values.put("email",email)
        values.put("password",password)
        values.put("role",role)

        val result=db.insert("users",null,values)
        return result != -1L
    }
    fun loginUser(
        email:String,
        password:String
    ): String?{

        val db=readableDatabase

        val cursor=db.rawQuery(
            "SELECT role FROM users WHERE email=? AND password=?",
            arrayOf(email,password)
        )
        var role: String?=null
        if(cursor.moveToFirst()){
            role=cursor.getString(0)
        }
        cursor.close()
        return role
    }
}