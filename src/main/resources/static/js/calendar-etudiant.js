/**
 * ─────────────────────────────────────────────────────────────────────────
 * SCRIPT : Calendrier et Export du Portail Étudiant (FST Settat)
 * ─────────────────────────────────────────────────────────────────────────
 * Gère le chargement dynamique de l'emploi du temps (FullCalendar) en combinant
 * les cours du sous-groupe et de la section entière, ainsi que l'export PDF.
 */
document.addEventListener('DOMContentLoaded', function() {
    
    // Récupération des données contextuelles injectées par Thymeleaf dans le DOM
    const groupeIdInput = document.getElementById('studentGroupeId');
    const niveauIdInput = document.getElementById('studentNiveauId'); // 🌟 Nouvel input caché requis dans votre HTML
    const calendarEl = document.getElementById('calendar');
    const nomClasseHeader = document.getElementById('nomClasseHeader');

    // Sécurité : Si les éléments essentiels du calendrier ne sont pas présents, on stoppe proprement
    if (!groupeIdInput || !calendarEl) return;

    const groupeId = groupeIdInput.value;
    // Récupération sécurisée du niveauId (fallback à vide si non défini temporairement)
    const niveauId = niveauIdInput ? niveauIdInput.value : ''; 
    const nomClasse = nomClasseHeader ? nomClasseHeader.innerText : 'Etudiant';

    // ─────────────────────────────────────────────────────────────────────────
    // 1. INITIALISATION ET CONFIGURATION DE FULLCALENDAR
    // ─────────────────────────────────────────────────────────────────────────
    
    /* * 🔥 MISE À JOUR CRITIQUE DU LIEN DE L'API :
     * On transmet désormais le groupeId ET le niveauId au contrôleur backend.
     * Cela permet de récupérer à la fois les TD/TP spécifiques du groupe de l'étudiant
     * et les cours magistraux mutualisés en "Section Entière".
     */
    const fluxEvenementsUrl = `/etudiant/planning/api/seances?groupeId=${groupeId}&niveauId=${niveauId}`;

    const calendar = new FullCalendar.Calendar(calendarEl, {
        initialView: 'timeGridWeek',
        headerToolbar: {
            left: 'prev,next today',
            center: 'title',
            right: 'dayGridMonth,timeGridWeek,timeGridDay'
        },
        locale: 'fr',
        slotMinTime: '08:00:00',
        slotMaxTime: '18:30:00',
        allDaySlot: false,
        weekends: false,
        editable: false,
        selectable: false,
        contentHeight: 'auto',
        
        // Source de données dynamique connectée à notre API de filtrage croisé
        events: fluxEvenementsUrl,
        
        // Injection d'info-bulles de description au survol d'un cours
        eventDidMount: function(info) {
            if (info.event.extendedProps && info.event.extendedProps.description) {
                info.el.setAttribute('title', info.event.extendedProps.description);
            }
        }
    });

    // Rendu graphique du calendrier à l'écran
    calendar.render();

    // ─────────────────────────────────────────────────────────────────────────
    // 2. GESTION DU MODULE D'EXPORTATION PDF (html2pdf)
    // ─────────────────────────────────────────────────────────────────────────
    const btnExport = document.getElementById('btnExportPDF');
    
    if (btnExport) {
        btnExport.addEventListener('click', function () {
            // Sélection de la zone de mise en page dédiée à l'impression
            const element = document.getElementById('pdfContent');
            if (!element) {
                console.error("❌ Élément conteneur '#pdfContent' introuvable dans le DOM.");
                return;
            }

            // Options calibrées sur-mesure pour un rendu d'emploi du temps FST optimal
            const options = {
                margin:       10,
                filename:     `Emploi_du_temps_${nomClasse.replace(/[^a-zA-Z0-9]/g, "_")}.pdf`,
                image:        { type: 'jpeg', quality: 0.98 },
                html2canvas:  { scale: 2, useCORS: true }, // Augmente la résolution pour éviter le flou du texte
                jsPDF:        { unit: 'mm', format: 'a4', orientation: 'landscape' } // Mode paysage requis pour les plannings
            };

            // Exécution du moteur de conversion HTML vers PDF
            html2pdf().set(options).from(element).save();
        });
    }
});