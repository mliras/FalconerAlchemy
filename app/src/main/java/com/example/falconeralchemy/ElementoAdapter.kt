package com.example.falconeralchemy

import android.content.ClipData
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView

class ElementoAdapter(
    private val elementos: List<Elemento>,
    private val onElementoClick: (Elemento) -> Unit
) : RecyclerView.Adapter<ElementoAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nombre: TextView = view.findViewById(R.id.textElemento)
        val imagen: ImageView = view.findViewById(R.id.imgElemento)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_elemento, parent, false)
        return ViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val elemento = elementos[position]
        holder.nombre.text = elemento.nombre
        holder.imagen.setImageResource(elemento.imagenResId)

        // Click simple (opcional)
        holder.itemView.setOnClickListener {
            onElementoClick(elemento)
        }

        // Drag and drop: inicia arrastre cuando el usuario toca el ítem
        holder.itemView.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                val data = ClipData.newPlainText("elemento", elemento.nombre)
                val shadowBuilder = View.DragShadowBuilder(view)
                view.startDragAndDrop(data, shadowBuilder, elemento, 0)
                true
            } else {
                false
            }
        }
    }

    override fun getItemCount(): Int = elementos.size
}