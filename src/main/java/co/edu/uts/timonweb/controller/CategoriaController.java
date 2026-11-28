package co.edu.uts.timonweb.controller;

import co.edu.uts.timonweb.form.CategoriaForm;
import co.edu.uts.timonweb.model.Categoria;
import co.edu.uts.timonweb.repository.CategoriaRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Categorías de producto (SDD-09): Administrador y Bodeguero. El listado y el formulario
 * van en la misma pantalla. No se inactiva una categoría con productos activos.
 */
@Controller
@RequestMapping("/bodega/categorias")
public class CategoriaController {

    private final CategoriaRepository categorias;

    public CategoriaController(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    @GetMapping
    public String listar(Model model) {
        return pantalla(new CategoriaForm(), model);
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        return pantalla(CategoriaForm.desde(buscar(id)), model);
    }

    @PostMapping("/guardar")
    public String guardar(@Valid @ModelAttribute("categoria") CategoriaForm form, BindingResult errores,
                          Model model, RedirectAttributes aviso) {
        if (!errores.hasFieldErrors("nombre") && nombreOcupado(form)) {
            errores.rejectValue("nombre", "duplicado", "Ya existe la categoría " + form.getNombre() + ".");
        }
        if (errores.hasErrors()) {
            return pantalla(form, model);
        }
        Categoria c = form.isNuevo() ? new Categoria() : buscar(form.getIdCategoria());
        c.setNombre(form.getNombre());
        try {
            categorias.save(c);
        } catch (DataIntegrityViolationException e) {
            errores.rejectValue("nombre", "duplicado", "Ya existe la categoría " + form.getNombre() + ".");
            return pantalla(form, model);
        }
        aviso.addFlashAttribute("aviso", (form.isNuevo() ? "Categoría creada: " : "Cambios guardados: ") + c.getNombre());
        return "redirect:/bodega/categorias";
    }

    @PostMapping("/{id}/inactivar")
    public String inactivar(@PathVariable Long id, RedirectAttributes aviso) {
        Categoria c = buscar(id);
        long enUso = categorias.contarProductosActivos(id);
        if (enUso > 0) {
            aviso.addFlashAttribute("error", "No se puede inactivar " + c.getNombre() + ": tiene "
                    + enUso + (enUso == 1 ? " producto activo" : " productos activos")
                    + ". Cámbialos de categoría o inactívalos primero.");
            return "redirect:/bodega/categorias";
        }
        c.setActivo(false);
        categorias.save(c);
        aviso.addFlashAttribute("aviso", "Categoría inactivada: " + c.getNombre());
        return "redirect:/bodega/categorias";
    }

    @PostMapping("/{id}/activar")
    public String activar(@PathVariable Long id, RedirectAttributes aviso) {
        Categoria c = buscar(id);
        c.setActivo(true);
        categorias.save(c);
        aviso.addFlashAttribute("aviso", "Categoría activada: " + c.getNombre());
        return "redirect:/bodega/categorias";
    }

    private String pantalla(CategoriaForm form, Model model) {
        model.addAttribute("categoria", form);
        model.addAttribute("lista", categorias.findAllByOrderByActivoDescNombreAsc());
        return "bodega/categorias";
    }

    private boolean nombreOcupado(CategoriaForm form) {
        return form.isNuevo()
                ? categorias.existsByNombreIgnoreCase(form.getNombre())
                : categorias.existsByNombreIgnoreCaseAndIdCategoriaNot(form.getNombre(), form.getIdCategoria());
    }

    private Categoria buscar(Long id) {
        return categorias.findById(id).orElseThrow(() -> Filtros.noEncontrado("La categoría"));
    }
}
