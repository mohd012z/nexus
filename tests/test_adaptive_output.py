from pathlib import Path
import unittest
root=Path(__file__).resolve().parents[1]
j=(root/'mobile/android/app/src/main/java/com/ifxhelper/nexus/RuntimePolicy.java').read_text()
c=(root/'mobile/android/app/src/main/cpp/engine.cpp').read_text()
ui=(root/'native.js').read_text()
class AdaptiveContract(unittest.TestCase):
 def test_adaptive_output_requested(self):
  self.assertIn('OUTPUT = 0',j)
 def test_counter_not_bounded_by_requested_sentinel(self):
  self.assertNotIn('output > OUTPUT',j)
 def test_no_fixed_byte_limit(self):
  self.assertNotIn('result.length > 65548',j)
  self.assertNotIn('output.size()<=65536',c)
 def test_context_budgets_generation(self):
  self.assertIn('msa::generation_budget',c)
  self.assertIn('i<generation_limit',c)
 def test_ui_reports_context_boundary(self):
  self.assertIn('Context window reached',ui)
if __name__=='__main__': unittest.main()
