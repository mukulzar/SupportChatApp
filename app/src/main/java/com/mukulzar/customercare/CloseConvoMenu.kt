package com.mukulzar.customercare

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.Toast
import androidx.appcompat.widget.PopupMenu
import com.google.firebase.auth.FirebaseAuth

class CloseConvoMenu {

    fun showMenu(context: Context, view: View, userUid: String) {
        val pop = PopupMenu(context, view)
        pop.inflate(R.menu.menu_user_chat)


        pop.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.logout_user -> {
                    FirebaseAuth.getInstance().signOut()

                    val intent = Intent(context, LoginScreen::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    context.startActivity(intent)

                    if (context is Activity) {
                        context.finish()
                    }
                    Toast.makeText(context, "Logged Out", Toast.LENGTH_SHORT).show()
                    true
                }

                else -> false
            }
        }

        try {
            val fieldMpopup = PopupMenu::class.java.getDeclaredField("mPopup")
            fieldMpopup.isAccessible = true
            val mPopup = fieldMpopup.get(pop)
            mPopup.javaClass
                .getDeclaredMethod("setForceShowIcon", Boolean::class.java)
                .invoke(mPopup, true)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        pop.show()
    }
}