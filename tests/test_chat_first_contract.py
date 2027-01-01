from pathlib import Path
import unittest
root=Path(__file__).resolve().parents[1]
template=(root/'template.html').read_text()
app=(root/'app.js').read_text()
native=(root/'native.js').read_text()
class ChatFirst(unittest.TestCase):
 def test_menu_closed_initially(self):
  self.assertIn('id="mobileMenuPanel" hidden',template)
  self.assertIn('id="mobileMenuToggle"',template)
 def test_no_placeholder_cards(self):
  self.assertNotIn("Planned · not active",app)
 def test_profile_is_one_shot(self):
  self.assertIn("let armedProfile='universal'",native)
  self.assertNotIn("agentSelect.value=Object.hasOwn(profiles,localStorage.getItem",native)
  self.assertIn("armProfile('universal');status('Generating locally…')",native)
 def test_models_catalog_collapsible(self):
  self.assertIn('<details class="section card" id="ggufCatalog" hidden>',template)
if __name__=='__main__': unittest.main()
