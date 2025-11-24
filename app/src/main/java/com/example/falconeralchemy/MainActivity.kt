package com.example.falconeralchemy

import android.graphics.Rect
import android.text.SpannableString
import android.text.Spanned
import android.text.style.SubscriptSpan
import android.text.style.RelativeSizeSpan
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.parcelize.Parcelize
import android.app.Dialog
import android.content.Context
import android.view.LayoutInflater
import android.widget.ImageButton
import androidx.appcompat.app.AlertDialog
import android.widget.RelativeLayout
import android.content.ClipData
import android.content.ClipDescription
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.DragEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.sqrt
import android.util.Log
import com.example.falconeralchemy.MainActivity.Companion.ICON_SIZE_COMPOSITION
import com.example.falconeralchemy.MainActivity.Companion.SCREEN_WIDTH
import java.lang.Integer.min

class MainActivity : AppCompatActivity() {

    private lateinit var compositionArea: RelativeLayout

    private lateinit var elementsRecyclerView: RecyclerView
    private lateinit var elementsAdapter: ElementsAdapter

    private val elementsInComposition = mutableListOf<ElementView>()
    private val discoveredElements = mutableListOf<ElementData>()
    private val availableElements = mutableSetOf<ElementData>()
    private val recipes = mutableMapOf<Set<String>, String>()
    private val explanations = mutableMapOf<Set<String>, String>()
    private val formulas = mutableMapOf<Set<String>, String>()

    data class ElementView(
        val textView: TextView,
        val elementType: String,
        var x: Float = 0f,
        var y: Float = 0f
    )

    data class ElementData(
        val name: String,
        val imageName: String,
        val displayName: String
    )

    companion object {
        var ICON_SIZE_COMPOSITION = 0
        var ICON_SIZE_LIST = 0
        var SCREEN_WIDTH = 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

// Tamaños dinámicos basados en el ancho de pantalla
        val screenWidth = resources.displayMetrics.widthPixels
//        Toast.makeText(this, "El ancho de la pantalla es "+screenWidth, Toast.LENGTH_SHORT).show()

        ICON_SIZE_COMPOSITION = (screenWidth * 0.20).toInt()   // 20% del ancho
        ICON_SIZE_LIST = (screenWidth * 0.10).toInt()          // 10% del ancho
        SCREEN_WIDTH = screenWidth

        setContentView(R.layout.activity_main)

        //inicializamos la composition area
        compositionArea = findViewById(R.id.composition_area)

        //inicializamos la parte de la izquierda
        elementsRecyclerView = findViewById(R.id.elements_recycler_view)

        //margenes del element list
        ViewCompat.setOnApplyWindowInsetsListener(elementsRecyclerView) { view, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            view.setPadding(
                view.paddingLeft,
                view.paddingTop+topInset+100,
                view.paddingRight,
                view.paddingBottom
            )
            insets
        }

        // Inicializa el RecyclerView
        setupElementsList()

        // Carga elementos y recetas desde CSV
        loadElementsFromCSV()
        loadRecipesFromCSV()

        // Configura el área de composición (drag & drop)
        setupCompositionArea()

        // 🔹 Restaurar estado si se ha girado el móvil
        if (savedInstanceState != null) {
            Log.d("MainActivity", "Restaurando estado previo...")

            // Recupera los elementos descubiertos
            val discoveredNames = savedInstanceState.getStringArrayList("discoveredElements") ?: arrayListOf()
            discoveredElements.clear()
            discoveredNames.forEach { name ->
                availableElements.find { it.name == name }?.let { discoveredElements.add(it) }
            }
            elementsAdapter.updateElements(discoveredElements)

            // Recupera los elementos colocados en la zona de composición
     //       val compositionList = savedInstanceState.getParcelableArrayList<ElementState>("compositionElements")
     //       compositionList?.forEach { elem ->
                // ⚠️ Aquí llamamos directamente a tu función actual para dibujarlos
     //           addElementToComposition(elem.name, elem.x, elem.y)
     //       }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_instrucciones -> {
                showInstructionsDialog()
                true
            }
            R.id.action_salir -> {
                finish() // Cierra la actividad actual
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showInstructionsDialog() {
        val dialog = Dialog(this)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.setContentView(R.layout.dialog_element_info)

        val messageTextView = dialog.findViewById<TextView>(R.id.dialog_message)
        val closeButton = dialog.findViewById<ImageButton>(R.id.dialog_close)
        val imageView = dialog.findViewById<ImageView>(R.id.dialog_image)

        imageView.visibility = View.GONE
        messageTextView.text = "El juego comienza con 5 componentes de la varianza. Intenta combinarlos para conseguir nuevos componentes y parámetros genéticos. El objetivo del juego es conseguir los 13 componentes o parámetros existentes. "

        closeButton.setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    private fun startElementDrag(element: ElementData) {
        // This would be called when user starts dragging from the list
        // You might want to create a floating drag preview here
    }

    //Esta funcion es la primera que se ejecuta. Prepara el ElementsAdapter
    private fun setupElementsList() {
        elementsAdapter = ElementsAdapter(availableElements.toList()) { element ->
            // Esto se ejecutara cuando se empiece a hacer un drag sobre aglgo.
            // Ahora no hace nada
            startElementDrag(element)
        }

        elementsRecyclerView.layoutManager = LinearLayoutManager(this)
        elementsRecyclerView.adapter = elementsAdapter

        val spacing = 24 // pixeles
        elementsRecyclerView.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(
                outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State
            ) {
                outRect.right = spacing
            }
        })
    }

    //Esta funcion carga todos los elementos en availableElements desde el CSV y deja los 4 elementos
    //iniciales listos
    private fun loadElementsFromCSV() {
        try {
            val inputStream = assets.open("elements.csv")
            val reader = BufferedReader(InputStreamReader(inputStream))

            reader.use { br ->
                br.readLine() // Skip header line
                br.forEachLine { line ->
                    val parts = line.split(",").map { it.trim() }
                    if (parts.size >= 3) {
                        val name = parts[0].lowercase()
                        val imageName = parts[1]
                        val displayName = parts[2]

                        //En availableElements se meten todos los elementos del juego
                        availableElements.add(ElementData(name, imageName, displayName))
                    }
                }
            }

            //discovered son los que salen en la parte izquierda
            discoveredElements.clear()
            // Add basic elements as discovered
            val basicElements = listOf("vd", "vi","va","vep","vet")
            basicElements.forEach { elementName ->
                val element = availableElements.find { it.name == elementName }
                if (element != null) {
                    // Mark as discovered (you might want to track this separately)
                    discoveredElements.add(element)
                }
            }

            //Actualizamos la vista:
            elementsAdapter.updateElements(discoveredElements)

        } catch (e: Exception) {
            Toast.makeText(this, "CSV not found, using default elements", Toast.LENGTH_SHORT).show()
              availableElements.clear()
              availableElements.addAll(listOf(
                  ElementData("va", "ic_va.png", "VA"),
              ))
              elementsAdapter.updateElements(availableElements.toList())
        }
    }

    private fun loadRecipesFromCSV() {
        try {
            val inputStream = assets.open("recipes.csv")
            val reader = BufferedReader(InputStreamReader(inputStream))

            reader.use { br ->
                br.readLine() // Skip header line
                br.forEachLine { line ->
                    val parts = line.split(",").map { it.trim().lowercase() }
                    if (parts.size >= 3) {
                        val ingredient1 = parts[0]
                        val ingredient2 = parts[1]
                        val result = parts[2]
                        val explanation = parts[3]
                        val formula = parts[4]
                        val ingredientSet = setOf(ingredient1, ingredient2)
                        recipes[ingredientSet] = result
                        explanations[ingredientSet]=explanation
                        formulas[ingredientSet]=formula
                    }
                }
            }


        } catch (e: Exception) {
            Toast.makeText(this, "Recipes CSV not found, using defaults", Toast.LENGTH_SHORT).show()
            recipes.clear()
            recipes[setOf("VA", "VI")] = "VD"
        }
    }

    private fun getElementImageResource(elementName: String): Int {
        val element = availableElements.find { it.name == elementName }
        return if (element != null) {
            val resourceName = element.imageName.replace(".png", "")
            val resourceId = resources.getIdentifier(resourceName, "drawable", packageName)
            if (resourceId != 0) resourceId else R.drawable.ic_default_element
        } else {
            R.drawable.ic_default_element
        }
    }


    private fun setupCompositionArea() {
        compositionArea.setOnDragListener { v, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    event.clipDescription.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)
                }

                DragEvent.ACTION_DRAG_ENTERED -> {
                    // opcional: resaltar sin borrar el fondo
                    v.background.alpha = 200 // semi-transparente para efecto
                    true
                }

                DragEvent.ACTION_DRAG_EXITED -> {
                    v.background.alpha = 255 // volver a opaco
                    true
                }

                DragEvent.ACTION_DRAG_ENDED -> {
                    v.background.alpha = 255
                    true
                }

                //Cuando se suelta un elemento que se esta drageando...
                DragEvent.ACTION_DROP -> {
                    val item = event.clipData.getItemAt(0)
                    val dragData = item.text.toString()
                    v.background.alpha = 255

                    //Obtiene la posicion X,Y de soltado
                    val dropX = event.x
                    val dropY = event.y

                    //Busca si se ha soltado sobre algo
                    val targetElement = findElementAtPosition(dropX, dropY)

                    if (targetElement != null) {

                        performAlchemy(dragData, targetElement, dropX, dropY)
                    } else {
                        addElementToComposition(dragData, dropX, dropY)
                    }

                    true
                }

                DragEvent.ACTION_DRAG_ENDED -> {
                    v.setBackgroundColor(Color.TRANSPARENT)
                    true
                }

                else -> false
            }
        }
    }

    private fun findElementAtPosition(x: Float, y: Float): ElementView? {
        val tolerance = 80f

        return elementsInComposition.find { element ->
            val elementCenterX = element.x + 40f
            val elementCenterY = element.y + 20f

            val distance = sqrt(
                (x - elementCenterX) * (x - elementCenterX) +
                        (y - elementCenterY) * (y - elementCenterY)
            )

            distance <= tolerance
        }
    }
/*
    private fun addElementToComposition(elementName: String, x: Float, y: Float) {
        val element = availableElements.find { it.name == elementName }
        val displayName = element?.displayName ?: elementName.capitalize()

        // Create ImageView with TextView overlay
        //val container = RelativeLayout(this)
        val container = RelativeLayout(this).apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.element_background)
            elevation = 8f // Da una ligera sombra si el tema lo permite
            setPadding(8, 8, 8, 8)
        }

        val imageView = ImageView(this).apply {
            setImageResource(getElementImageResource(elementName))
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        val textView = TextView(this).apply {
            text = displayName
            textSize = 12f
            setTextColor(Color.WHITE)
            setShadowLayer(2f, 1f, 1f, Color.BLACK)
        }

        // Add ImageView and TextView to container
        container.addView(imageView, RelativeLayout.LayoutParams(160, 160))
        val textParams = RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            addRule(RelativeLayout.CENTER_IN_PARENT)
        }
        container.addView(textView, textParams)

        // Set position in composition area
        val layoutParams = RelativeLayout.LayoutParams(160, 160)
        layoutParams.leftMargin = (x - 65f).toInt().coerceAtLeast(0)
        layoutParams.topMargin = (y - 65f).toInt().coerceAtLeast(0)
        container.layoutParams = layoutParams

        val elementData = ElementView(textView, elementName, x, y)

        container.tag = elementData
        compositionArea.addView(container)

        // Create element view wrapper
        elementsInComposition.add(elementData)

        // Make draggable
        makeElementDraggable(elementData, container)
    }
*/

//Esta es la funcion que dibuja un elemento en la parte de la derecha
private fun addElementToComposition(elementName: String, x: Float, y: Float) {
    val element = availableElements.find { it.name == elementName }
    val displayName = element?.displayName ?: elementName.replaceFirstChar { it.uppercase() }

    //Genera un icono con bordes redondeados y unos margenes de 8 pixels.
    // El tamaño es de 180 pixeles, pero eso se setea mas adelante
    // 🔹 Creamos el contenedor principal con fondo y borde redondeado
    val container = RelativeLayout(this).apply {
        background = ContextCompat.getDrawable(this@MainActivity, R.drawable.element_background)
        elevation = 6f
        setPadding(8, 8, 8, 8)
    }

    // 🔹 Hacemos la imagen más pequeña para dejar visible el borde del fondo
    val imageView = ImageView(this).apply {
        setImageResource(getElementImageResource(elementName))
      ///////  scaleType = ImageView.ScaleType.CENTER_CROP
        setBackgroundColor(Color.TRANSPARENT)
    }
//    val imageParams = RelativeLayout.LayoutParams(150, 150).apply {
//        addRule(RelativeLayout.CENTER_IN_PARENT)
//    }

    val imageParams = RelativeLayout.LayoutParams(
        min(150,(SCREEN_WIDTH* 0.123).toInt()),
        min(150,(SCREEN_WIDTH * 0.123).toInt())
        ).apply {
        addRule(RelativeLayout.CENTER_IN_PARENT)
    }

    // 🔹 Texto centrado encima de la imagen
    val textView = TextView(this).apply {
        text = displayName
        textSize = 12f
        setTextColor(Color.WHITE)
        setShadowLayer(2f, 1f, 1f, Color.BLACK)
    }

    val textParams = RelativeLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply {
        addRule(RelativeLayout.CENTER_IN_PARENT)
    }

    // Añadimos las vistas al contenedor
    container.addView(imageView, imageParams)
    //container.addView(textView, textParams)

    // 🔹 Ajustamos el tamaño y posición del contenedor (un poco mayor que la imagen)
//    val layoutParams = RelativeLayout.LayoutParams(180, 180)
    val layoutParams = RelativeLayout.LayoutParams(
        min(180,(SCREEN_WIDTH * 0.147).toInt()),
        min(180,(SCREEN_WIDTH * 0.147).toInt())
    ).apply {
        //addRule(RelativeLayout.CENTER_IN_PARENT)
    }

    layoutParams.leftMargin = (x - 90f).toInt().coerceAtLeast(0)
    layoutParams.topMargin = (y - 90f).toInt().coerceAtLeast(0)
    container.layoutParams = layoutParams

    val elementData = ElementView(textView, elementName, x, y)
    container.tag = elementData
    compositionArea.addView(container)
    elementsInComposition.add(elementData)

    //Con esto hacemos que la podamos mover por el lado derecho
    makeElementDraggable(elementData, container)
}

    private fun makeElementDraggable(elementData: ElementView, container: View) {
        container.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                val item = ClipData.Item(elementData.elementType)
                val dragData = ClipData(
                    elementData.elementType,
                    arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                    item
                )

                val shadow = View.DragShadowBuilder(v)
                v.tag = elementData

                v.startDragAndDrop(dragData, shadow, v, 0)
                removeElementFromComposition(elementData, container)

                true
            } else {
                false
            }
        }
    }

    private fun removeElementFromComposition(elementData: ElementView, container: View) {
        compositionArea.removeView(container)
        elementsInComposition.remove(elementData)
    }

    private fun performAlchemy(draggedElement: String, targetElement: ElementView, x: Float, y: Float) {
        val elementSet = setOf(draggedElement, targetElement.elementType)
        val result = recipes[elementSet]

        if (result != null) {
            val dialog = Dialog(this)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.setContentView(R.layout.dialog_element_info2)

            val bottomImage = dialog.findViewById<ImageView>(R.id.dialog_bottom_image)
            bottomImage.visibility = View.VISIBLE

            val formulaName = formulas[elementSet]
            if (!formulaName.isNullOrEmpty()) {
                val resourceName = formulaName.replace(".jpg", "")
                val resId = dialog.context.resources.getIdentifier(resourceName, "drawable", dialog.context.packageName)

                if (resId != 0) {
                    bottomImage.setImageResource(resId)
                    bottomImage.visibility = View.VISIBLE
                } else {
                    bottomImage.visibility = View.GONE
                }
            }
            else {
                bottomImage.visibility = View.GONE
            }


            val messageTextView = dialog.findViewById<TextView>(R.id.dialog_message)
            val imageView = dialog.findViewById<ImageView>(R.id.dialog_image)
            val closeButton = dialog.findViewById<ImageButton>(R.id.dialog_close)

            messageTextView.text = explanations[elementSet]


       /*     if (imageResId != null) {
                imageView.setImageResource(imageResId)
                imageView.visibility = View.VISIBLE
            } else {
                imageView.visibility = View.GONE
            }
*/
            closeButton.setOnClickListener { dialog.dismiss() }

            dialog.show()

            // Remove both elemnts
            val targetContainer = compositionArea.findViewWithTag<View>(targetElement)
            val draggedElementInComposition = elementsInComposition.find { it.elementType == draggedElement }

            if (targetContainer != null) {
                removeElementFromComposition(targetElement, targetContainer)
            }

            draggedElementInComposition?.let {
                val draggedContainer = compositionArea.findViewWithTag<View>(it)
                if (draggedContainer != null) {
                    removeElementFromComposition(it, draggedContainer)
                }
            }


            // Add new result element
            addElementToComposition(result, x, y)

            // Add to available elements if not already there
            addNewElementToList(result)

            // Show success message
            val element = availableElements.find { it.name == result }
            val displayName = element?.displayName ?: result.capitalize()



        } else {
            addElementToComposition(draggedElement, x, y)

        }
    }

    private fun addNewElementToList(elementName: String) {
        val newElement = availableElements.find { it.name == elementName }

        if (newElement != null && !discoveredElements.any { it.name == elementName }) {
            discoveredElements.add(newElement)
            elementsAdapter.updateElements(discoveredElements)
        } else
        {
            if (newElement == null) {
                val newElement2 = ElementData(
                    name = elementName,
                    imageName = "ic_default_element.png",
                    displayName = elementName.replaceFirstChar { it.uppercase() }
                )
                discoveredElements.add(newElement2)
                elementsAdapter.updateElements(discoveredElements)
            }
        }

        // 🔹 NUEVO: Mostrar diálogo al llegar a 13 elementos
        if (discoveredElements.size == 13) {
            val dialog = Dialog(this)
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.YELLOW)) // fondo amarillo
            dialog.setContentView(R.layout.dialog_element_info)

            val messageTextView = dialog.findViewById<TextView>(R.id.dialog_message)
            val closeButton = dialog.findViewById<ImageButton>(R.id.dialog_close)
            val imageView = dialog.findViewById<ImageView>(R.id.dialog_image)

            imageView.visibility = View.GONE
            messageTextView.text = "MUY BIEN, LO HAS CONSEGUIDO"

            closeButton.setOnClickListener { dialog.dismiss() }

            dialog.show()
        }

    }

    private fun clearComposition() {
        elementsInComposition.clear()
        compositionArea.removeAllViews()

    }
}

// Adapter para el RecyclerView de elementos
class ElementsAdapter(
    private var elements: List<MainActivity.ElementData>,
    private val onElementClick: (MainActivity.ElementData) -> Unit
) : RecyclerView.Adapter<ElementsAdapter.ElementViewHolder>() {

    fun updateElements(newElements: List<MainActivity.ElementData>) {
        elements = newElements
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ElementViewHolder {
        val view = LinearLayout(parent.context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16, 8, 12, 8)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (SCREEN_WIDTH * 0.15).toInt()
                //ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
/*imageParams = RelativeLayou
        val imageView = ImageView(parent.context).apply {
            id = View.generateViewId()
            layoutParams = LinearLayout.LayoutParams(120, 120).apply {
                marginEnd = 16
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        view.addView(imageView)
*/
        return ElementViewHolder(view)
    }

    private fun showElementDialog(context: Context, elementName: String) {
        val dialog = AlertDialog.Builder(context).create()

        val message = when (elementName.lowercase()) {
            "vgnoa", "VGNOA" -> ";La union de VI+VD es la varianza genética no aditiva, todo lo que son interacciones génicas, ya sean dentro de un mismo gen, como entre diferentes genes."
            "vp", "VP" -> "ic_vp.png;VP: La varianza fenotípica mide la dispersión de las variables cuantitativas; asumiendo cov-GXE=0, es la suma de la varianza genética y ambiental."
            "r", "R" -> "ic_r.png;R: La repetibilidad es la proporción de la proporción de la varianza fenotípica debida a las diferencias genéticas más las del ambiente permanente."
            "h2", "H2" -> "ic_h2.png;H2: El determinismo genético expresa en qué grado los fenotipos están determinados por los genotipos."
            "h2min", "h2min" -> "ic_h2min.png;h2: La heredabilidad es la proporción de la varianza fenotípica que se debe a la varianza genética aditiva."
            "vg", "VG" -> "ic_vg.png;VG es la varianza debida a la acción de todos los efectos genéticos de los individuos."
            "ve", "VE" -> "ic_ve.png;VE es la varianza debida a todos aquellos efectos no genéticos que afectan a un caracter."
            "vep", "VEp" -> "ic_vep.png;VEp es la varianza debida a los efectos del ambiente que se repiten en todos los registros de un individuo."
            "vg_vep", "VG_VEP" -> ";Esta combinación constituye la varianza debida a los efectos genéticos más los del ambiente permanente."
            "vet","VEt"-> "ic_vet.png;VEt es la varianza debida a los efectos ambientales que no afectan por igual a todos los registros de un individuo."
            "va","VA"-> "ic_va.png;VA es la varianza basada en los efectos genéticos aditivos de todos los loci que influyen sobre un caracter."
            "vd","VD" -> "ic_vd.png;VD es la varianza debida a los efectos genéticos no aditivos originados por las interacciones entre alelos del mismo gen, para el conjunto de loci que afectan a un caracter."
            "vi","VI" -> "ic_vi.png;VI es la varianza debida a los efectos genéticos no aditivos originados por las interacciones entre alelos de los distintos genes que afectan a un caracter."
            else -> ""
        }

        // 🔹 Separar la parte izquierda (imagen) de la derecha (texto)
        val parts = message.split(";", limit = 2)
        val imageName = parts.getOrNull(0)?.trim()
        val text = parts.getOrNull(1)?.trim() ?: ""

        //Dialogo que aparece cuando clicas en un elemento
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_element_info, null)

        // 🔹 Mostrar imagen si existe
        val imageView = dialogView.findViewById<ImageView>(R.id.dialog_image)
        if (!imageName.isNullOrEmpty()) {
            val resId = context.resources.getIdentifier(
                imageName.substringBeforeLast(".png"), // quitamos la extensión si la hay
                "drawable",
                context.packageName
            )
            if (resId != 0) {
                imageView.setImageResource(resId)
                imageView.visibility = View.VISIBLE
            } else {
                imageView.visibility = View.GONE
            }
        } else {
            imageView.visibility = View.GONE
        }

        //Seteamos el texto
        val messageTextView = dialogView.findViewById<TextView>(R.id.dialog_message)
        messageTextView.text = text

        //Seteamos el boton de cierre
        val closeButton = dialogView.findViewById<ImageButton>(R.id.dialog_close)
        closeButton.setOnClickListener { dialog.dismiss() }

        dialog.setView(dialogView)
        dialog.show()
    }

    override fun onBindViewHolder(holder: ElementViewHolder, position: Int) {
        val element = elements[position]
        holder.bind(element)

        holder.itemView.setOnClickListener {
            showElementDialog(holder.itemView.context, element.name)
        }
    }

    /*
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // Guardamos los elementos descubiertos
        val discoveredNames = discoveredElements.map { it.name }
        outState.putStringArrayList("discoveredElements", ArrayList(discoveredNames))

        // Guardamos los elementos que están en la composición
        val compositionData = elementsInComposition.map {
            "${it.elementType},${it.x},${it.y}"
        }
        outState.putStringArrayList("compositionElements", ArrayList(compositionData))
    }
*/

    override fun getItemCount() = elements.size

    inner class ElementViewHolder(private val container: LinearLayout) : RecyclerView.ViewHolder(container) {
        private val imageView = ImageView(container.context).apply {
            layoutParams = LinearLayout.LayoutParams(
                min(110,(SCREEN_WIDTH * 0.1).toInt()),
                min(110,(SCREEN_WIDTH * 0.1).toInt())
            ).apply {
                marginEnd = 24
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        private val textView = TextView(container.context).apply {
            textSize = 16f
            setTextColor(Color.BLACK)
        }

        init {
            container.addView(imageView)
            container.addView(textView)

            var downX = 0f
            var downY = 0f

            container.setOnTouchListener { v, event ->
                val element = elements[adapterPosition]

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.x
                        downY = event.y
                        false // permitimos que también llegue a onClick
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = Math.abs(event.x - downX)
                        val dy = Math.abs(event.y - downY)

                        if (dx > 10 || dy > 10) {
                            // iniciar drag si el movimiento supera el umbral
                            val item = ClipData.Item(element.name)
                            val dragData = ClipData(
                                element.name,
                                arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                                item
                            )

                            val shadow = View.DragShadowBuilder(v)
                            v.startDragAndDrop(dragData, shadow, element, 0)
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }
/*
            container.setOnTouchListener { v, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    val element = elements[adapterPosition]
                    val item = ClipData.Item(element.name)
                    val dragData = ClipData(
                        element.name,
                        arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                        item
                    )

                    val shadow = View.DragShadowBuilder(v)
                    v.startDragAndDrop(dragData, shadow, element, 0)
                    true
                } else {
                    false
                }
            }
  */
        }

        fun formatTextWithSubscript(text: String): SpannableString {
            val spannable = SpannableString(text)

            if ((text=="VEp") || (text=="VEt") || (text=="VEP") || (text=="VET")){
                spannable.setSpan(SubscriptSpan(), 2, 3, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if ((text=="VA") || (text=="VI") || (text=="VD") || (text=="H2") || (text=="h2") ){
                spannable.setSpan(SubscriptSpan(), 1, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if ((text=="Vgnoa")  ){
                spannable.setSpan(SubscriptSpan(), 1, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            return spannable
        }

        fun bind(element: MainActivity.ElementData) {
            //textView.text = element.displayName
            textView.text = formatTextWithSubscript(element.displayName)
            textView.apply {
                textSize = 16f
                setLineSpacing(4f, 1f)       // espacio adicional entre líneas
                includeFontPadding = true    // fuerza espacio para sub/superíndices
                setPadding(0, 4, 0, 4)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.MATCH_PARENT // usar todo el alto disponible
                )
            }
            // Load image resource
            val resourceName = element.imageName.replace(".png", "")
            val resourceId = container.context.resources.getIdentifier(
                resourceName,
                "drawable",
                container.context.packageName
            )

            if (resourceId != 0) {
                imageView.setImageResource(resourceId)
            } else {
                imageView.setImageResource(R.drawable.ic_default_element)
            }
        }
    }
}